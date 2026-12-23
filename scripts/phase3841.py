"""Focused statistics regression. From repo root, on the dedicated emulator only."""
import argparse
from pathlib import Path
import subprocess
import time

import phase384 as qa


def prepare(app, tests):
    probe = app / "Probe.kt"
    qa.patch(probe, "  val queries =", """  val mainSql = AtomicInteger()
  val stats = AtomicInteger()
  val draws = AtomicInteger()
  val cancelled = AtomicInteger()
  val queries =""")
    qa.patch(probe, "    queries.incrementAndGet()", """    queries.incrementAndGet()
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) mainSql.incrementAndGet()""")
    vm = app / "ui/overview/OverviewViewModel.kt"
    qa.patch(vm, "import kotlinx.coroutines.flow.combine",
             "import kotlinx.coroutines.flow.combine\nimport kotlinx.coroutines.flow.onCompletion")
    qa.patch(vm, "else engine.overviewState(it) }", """else engine.overviewState(it).onCompletion { cause ->
      if (cause is kotlinx.coroutines.CancellationException) com.mymoney.app.Probe.cancelled.incrementAndGet()
    } }""")
    screen = app / "ui/screens/analytics/AnalyticsScreen.kt"
    qa.patch(screen, "  var showCycles by", """  androidx.compose.runtime.SideEffect { com.mymoney.app.Probe.stats.incrementAndGet() }
  var showCycles by""")
    qa.patch(screen, "Canvas(Modifier.size(184.dp)) {", """Canvas(Modifier.size(184.dp)) {
      com.mymoney.app.Probe.draws.incrementAndGet()""")
    anchor = "  @Test fun continuousUse()"
    code = Path("benchmarks/phase3841/StatisticsScenario.kt.inc").read_text(encoding="utf8")
    qa.patch(tests / "Phase384StressTest.kt", anchor, "  " + code.strip() + "\n\n" + anchor)


def run(folder, gpu, reopen):
    qa.guard()
    renderer = qa.adb("shell", "dumpsys SurfaceFlinger | grep '^GLES:'")
    if (b"NVIDIA" if gpu == "host" else b"SwiftShader") not in renderer:
        raise RuntimeError(renderer)
    folder.mkdir(parents=True)
    (folder/"renderer.txt").write_bytes(renderer)
    qa.install()
    with (folder/"logcat.txt").open("xb") as log, (folder/"runner.txt").open("xb") as runner, \
            (folder/"adb.txt").open("x", encoding="utf8") as samples:
        events = subprocess.Popen(qa.ADB + ["logcat", "-T", "1", "-v", "threadtime", "-b", "events",
            "-b", "main", "-b", "system", "-s", "am_crash", "am_anr", "am_proc_died", "am_kill",
            "AndroidRuntime:E", "Choreographer:I", "HWUI:I", "OpenGLRenderer:I", "SurfaceSyncGroup:W",
            "Watchdog:W", "InputDispatcher:E", "ActivityManager:E", "SQLiteLog:E", "TestRunner:I"], stdout=log)
        try:
            start = time.monotonic()
            p = subprocess.Popen(qa.instrument("Phase384StressTest#cycleStress", gpu=gpu,
                                              reopen=str(reopen).lower()),
                                 stdout=runner, stderr=subprocess.STDOUT)
            while p.poll() is None:
                try:
                    p.wait(timeout=30)
                except subprocess.TimeoutExpired:
                    try:
                        qa.snapshot(samples)
                        print(qa.adb("shell", "dumpsys gfxinfo " + qa.APP +
                              " | grep -E 'Total frames|Janky frames|percentile|Slow UI|Slow issue|Missed Vsync'")
                              .decode(errors="replace"), file=samples, flush=True)
                    except subprocess.SubprocessError as e:
                        print("snapshot failed", type(e).__name__, file=samples, flush=True)
            print("wall_seconds", time.monotonic()-start, file=samples)
        finally:
            events.terminate()
            events.wait()
    for name, remote in [("samples.csv","phase384.csv"), ("main-thread.txt","phase384-main.txt"),
                         ("switches.csv","switches.csv")]:
        (folder/name).write_bytes(qa.adb("exec-out","run-as",qa.APP,"cat","files/"+remote))
    (folder/"exit.txt").write_bytes(qa.adb("shell","dumpsys","activity","exit-info",qa.APP))
    if p.returncode or b"OK (1 test)" not in (folder/"runner.txt").read_bytes():
        raise RuntimeError(folder/"runner.txt")
    print(gpu, "PASS")


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("mode", choices=["build","host","swiftshader"])
    cli.add_argument("folder", type=Path, nargs="?")
    cli.add_argument("--reopen", action="store_true",
                     help="Repeat the read stress on the already audited SwiftShader database")
    args = cli.parse_args()
    if args.mode == "build":
        qa.build(prepare)
    elif args.folder:
        if args.reopen and args.mode != "swiftshader":
            cli.error("Reopen requires the SwiftShader dataset with two completed audits")
        run(args.folder,args.mode,args.reopen)
    else:
        cli.error("Provide a fresh output folder")
