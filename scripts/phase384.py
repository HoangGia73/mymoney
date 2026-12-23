"""Phase 3.8.4. Run from the repo root on an isolated MyMoney384QA AVD."""
import argparse
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
import time

APP = "com.mymoney.app"
RUN = APP + ".test/" + APP + ".data.local.DatabaseTestRunner"
LAB = Path("build/phase384").resolve()
ADB = ["adb", "-s", "emulator-5564"]


def adb(*args):
    return subprocess.check_output(ADB + list(args), timeout=30)


def guard():
    if adb("emu", "avd", "name").splitlines()[0] != b"MyMoney384QA":
        raise RuntimeError("Use a dedicated QA emulator")


def patch(file, before, after):
    data = file.read_text(encoding="utf8")
    if data.count(before) != 1:
        raise RuntimeError(f"Unrecognized source in {file.name}")
    file.write_text(data.replace(before, after), encoding="utf8")


def build(prepare=None):
    # Recreate inputs only in an ignored lab. Leave production source sets intact.
    LAB.mkdir(parents=True, exist_ok=True)
    for path in ("app/src", "app/schemas", "gradle"):
        shutil.copytree(path, LAB / path, dirs_exist_ok=True)
    for path in ("gradlew.bat", "settings.gradle.kts", "build.gradle.kts", "gradle.properties",
                 "local.properties", "app/build.gradle.kts", "app/proguard-rules.pro"):
        if Path(path).is_file():
            shutil.copyfile(path, LAB / path)
    src = LAB / "app/src"
    app = src / "main/kotlin/com/mymoney/app"
    tests = src / "androidTest/kotlin/com/mymoney/app/data/local"
    patch(app / "data/local/database/MyMoneyDatabase.kt", '"mymoney.db"', '"phase384-stress.db"')
    patch(app / "data/local/database/MyMoneyDatabase.kt", "DATABASE_NAME),",
          """DATABASE_NAME)
          .setQueryCallback({ sql, _ -> com.mymoney.app.Probe.query(sql) }, java.util.concurrent.Executor { it.run() }),""")
    patch(app / "MainActivity.kt", "    setContent {", """    Probe.watch(this, accountScope, overviewViewModel, walletViewModel, transactionHistoryViewModel)
    setContent {""")
    patch(app / "ui/navigation/MyMoneyApp.kt", "  val pages = rememberSaveableStateHolder()",
          """  androidx.compose.runtime.SideEffect { com.mymoney.app.Probe.compositions.incrementAndGet() }
  val pages = rememberSaveableStateHolder()""")
    patch(tests / "Phase38BaselineTest.kt", "private suspend fun generate(", "internal suspend fun generate(")
    shutil.copyfile("benchmarks/phase384/Probe.kt", app / "Probe.kt")
    for test in Path("benchmarks/phase384").glob("*Test.kt"):
        shutil.copyfile(test, tests / test.name)
    if prepare is not None:
        prepare(app, tests)
    subprocess.run([str(LAB / "gradlew.bat"), "assembleDebug", "assembleDebugAndroidTest",
                    "--max-workers=1", "-Pkotlin.compiler.execution.strategy=in-process"], cwd=LAB, check=True)
    for apk in (LAB / "app/build/outputs/apk").rglob("*.apk"):
        print(apk.name, hashlib.sha256(apk.read_bytes()).hexdigest())


def install():
    for name in ("debug/app-debug.apk", "androidTest/debug/app-debug-androidTest.apk"):
        print(adb("install", "-r", str(LAB / "app/build/outputs/apk" / name)).decode())


def instrument(cls, **params):
    command = ADB + ["shell", "am", "instrument", "-w", "-r"]
    for key, value in {"class": APP + ".data.local." + cls, **params}.items():
        command.extend(["-e", key, str(value)])
    return command + [RUN]


def snapshot(f):
    print(time.strftime("%FT%T%z"), file=f)
    for cmd, pattern in [
        ("dumpsys meminfo " + APP, r"MEMINFO|Native Heap|Dalvik Heap|TOTAL|Java Heap|Views:|Activities:|AppContexts:|SQL|phase384|Cursor|SQLite"),
        ("dumpsys power", r"Wake Locks:|com\.mymoney\.app|mWakefulness="),
        ("dumpsys cpuinfo", r"com\.mymoney\.app|CPU usage from"),
    ]:
        for line in adb("shell", cmd).decode(errors="replace").splitlines():
            if re.search(pattern, line):
                print(line, file=f)
    f.flush()


def stress(folder, size, seconds):
    folder.mkdir(parents=True)
    monitor = (folder/"logcat.txt").open("xb")
    events = subprocess.Popen(ADB + ["logcat", "-T", "1", "-v", "threadtime", "-b", "events",
                              "-b", "main", "-b", "system", "-s", "am_crash", "am_anr", "am_proc_died",
                              "AndroidRuntime:E", "Choreographer:I", "StrictMode:E", "SQLiteLog:E",
                              "CursorWindow:E", "ActivityThread:E", "TestRunner:I"], stdout=monitor)
    with (folder/"runner.txt").open("xb") as log, (folder/"adb.txt").open("x", encoding="utf8") as f:
        start = time.monotonic()
        p = subprocess.Popen(instrument("Phase384StressTest#continuousUse", size=size, seconds=seconds),
                             stdout=log, stderr=subprocess.STDOUT)
        while p.poll() is None:
            try:
                p.wait(timeout=6 if time.monotonic()-start < 35 else 45)
            except subprocess.TimeoutExpired:
                try:
                    snapshot(f)
                except (subprocess.TimeoutExpired,subprocess.CalledProcessError) as e:
                    print("ADB snapshot failed", type(e).__name__, file=f, flush=True)
        print("wall_seconds", time.monotonic()-start, file=f)
    events.terminate()
    events.wait()
    monitor.close()
    for name, cmd in (
        ("samples.csv", ["exec-out", "run-as", APP, "cat", "files/phase384.csv"]),
        ("main-thread.txt", ["exec-out","run-as",APP,"cat","files/phase384-main.txt"]),
        ("exit.txt", ["shell", "dumpsys", "activity", "exit-info", APP]),
    ):
        (folder/name).write_bytes(adb(*cmd))
    if p.returncode or b"OK (1 test)" not in (folder/"runner.txt").read_bytes():
        raise RuntimeError(f"Inspect {folder}/runner.txt")
    print(size, seconds, "PASS", flush=True)


def run_test(path, cls, **params):
    with path.open("xb") as log:
        subprocess.run(instrument(cls, **params), stdout=log, stderr=subprocess.STDOUT, check=True)
    if b"OK (1 test)" not in path.read_bytes():
        raise RuntimeError(path)
    print(path.name, "PASS", flush=True)


def recovery(folder, points):
    folder.mkdir(parents=True, exist_ok=True)
    cls = "Phase384StressTest#interruption"
    for point in points or ["draft","save","edit","delete","transfer","statistics","history","saved"]:
        guard()
        marker = ["run-as", APP, "cat", "files/phase384-ready"]
        adb("shell", "run-as", APP, "rm", "-f", "files/phase384-ready")
        with (folder/f"{point}-prepare.txt").open("xb") as log:
            p = subprocess.Popen(instrument(cls, point=point, stage="prepare"), stdout=log, stderr=subprocess.STDOUT)
            end = time.monotonic()+60
            while time.monotonic()<end:
                status = subprocess.run(ADB+["shell",*marker],capture_output=True)
                if status.returncode==0 and status.stdout.strip()==point.encode():
                    break
                if p.poll() is not None:
                    raise RuntimeError(point)
                time.sleep(.2)
            else:
                raise TimeoutError(point)
            pid = adb("shell","pidof",APP).strip()
            if not pid.isdigit():
                raise RuntimeError("PID missing")
            adb("shell","am","force-stop",APP)
            p.wait(timeout=15)
            if subprocess.run(ADB+["shell","pidof",APP],capture_output=True).stdout.strip():
                raise RuntimeError("Process survived")
            log.write(b"\nmarker="+status.stdout+b" pid="+pid+b" verified gone\n")
        run_test(folder/f"{point}-verify.txt", cls, point=point, stage="verify")


def diagnostics(folder, groups):
    folder.mkdir(parents=True, exist_ok=True)
    for group in groups or ["fixtures","probe","queries","cpu","components","account"]:
        if group=="fixtures":
            run_test(folder/"generate.txt","Phase384StressTest#prepareDiagnostics")
        elif group=="probe":
            for n in [0,1000,10000]:
                run_test(folder/f"save-{n}.txt","Phase384StressTest#saveAuditProbe", size=n)
                run_test(folder/f"audit-{n}.txt","Phase38UiAuditTest",phase38Size=n)
        elif group=="cpu":
            for kind in ["overview","edit"]:
                run_test(folder/f"cpu-{kind}.txt","Phase38CpuWorkloadTest",phase38="true",phase38CpuKind=kind)
        else:
            name = {"queries":"QueryAudit","components":"ComponentProfile","account":"AccountDetailBenchmark"}[group]
            run_test(folder/f"{group}.txt",f"Phase38{name}Test",phase38="true")
            names = ["extra-query-plans"] if group=="queries" else [
                ("components" if group=="components" else "account-detail")+"-"+str(n) for n in [0,1000,10000,50000,100000]]
            for key in names:
                file = f"phase38-{key}.json"
                (folder/file).write_bytes(adb("exec-out","run-as",APP,"cat","files/"+file))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=["build", "install", "stress","recovery","diagnostics"])
    parser.add_argument("output", nargs="?", type=Path)
    parser.add_argument("runs", nargs="*", help="size:seconds")
    args = parser.parse_args()
    if args.mode == "build":
        build()
    else:
        guard()
        if args.mode == "install":
            install()
        elif args.mode == "recovery":
            recovery(args.output,args.runs)
        elif args.mode == "diagnostics":
            diagnostics(args.output,args.runs)
        else:
            for run in args.runs:
                n, duration = map(int, run.split(":"))
                stress(args.output / f"stress-{n}", n, duration)
