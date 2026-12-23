"""Dựng bản QA bên dưới build/, không can thiệp mã nguồn hoặc CSDL thật."""
import re
import shutil
import subprocess
import sys
from pathlib import Path

OUT = Path("benchmarks/results/phase383-20261215")
ADB = str(Path.home() / "AppData/Local/Android/Sdk/platform-tools/adb.exe")
APP = "com.mymoney.app"
RUNNER = APP + ".test/" + APP + ".data.local.DatabaseTestRunner"
SIZES = (0,1000,10000,50000,100000)


def build(label, lab, log):
    if not lab.exists():
        lab.mkdir(parents=True)
        for name in ["app/src","gradle","app/schemas"]:
            shutil.copytree(name,lab/name)
        for name in ["gradlew.bat","settings.gradle.kts","build.gradle.kts","gradle.properties","local.properties","app/build.gradle.kts"]:
            shutil.copyfile(name,lab/name)
        manifest = lab/"app/src/main/AndroidManifest.xml"
        manifest.write_text(manifest.read_text(encoding="utf8").replace(".MyMoneyApplication","android.app.Application"),encoding="utf8")
        activity = next(lab.rglob("Phase38BenchmarkActivity.kt"))
        s = activity.read_text(encoding="utf8").replace("private val sqlCounts", "val sqlCounts")
        s = s.replace("  companion object {", """  companion object {
    val commits = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    fun mark(key: String) { commits.getOrPut(key) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet() }
""")
        activity.write_text(s,encoding="utf8")
        probes = ("HomeScreen","WalletScreen","AccountDetailScreen","TransactionEditorScreen",
                  "TransactionHistoryScreen","TransactionDetailScreen","AnalyticsScreen","SettingsScreen",
                  "HistoryList","TransactionRow","MainNavigation","AccountSummary")
        for path in (lab/"app/src/main").rglob("*.kt"):
            s = path.read_text(encoding="utf8")
            for name in probes:
                pattern = r"(fun " + name + r"\([^{]*?\) \{)"
                hook = 'androidx.compose.runtime.SideEffect { com.mymoney.app.Phase38BenchmarkActivity.mark("' + name + '") }'
                s = re.sub(pattern, lambda m: m[1]+"\n  "+hook,s)
            if path.name=="AccountScreens.kt":
                marker = 'androidx.compose.runtime.SideEffect { com.mymoney.app.Phase38BenchmarkActivity.mark("AccountRow") }'
                if "detail.history.forEach { item ->" in s:
                    s=s.replace("detail.history.forEach { item ->","detail.history.forEach { item ->\n          "+marker)
                else:
                    assert "fun AccountHistoryRow(" in s
                    s = re.sub(r"(fun AccountHistoryRow\([^{]*?\) \{)", lambda m:m[1]+"\n  "+marker,s)
            path.write_text(s,encoding="utf8")
    target=next((lab/"app/src/androidTest").rglob("DatabaseTestRunner.kt")).parent
    shutil.copyfile("benchmarks/phase383/Phase383UiTest.kt",target/"Phase383UiTest.kt")
    with (OUT/(log+".txt")).open("xb") as stream:
        subprocess.run([str(lab.resolve()/"gradlew.bat"),"assembleDebug","assembleDebugAndroidTest","--max-workers=1","--no-daemon"],
                       cwd=lab,stdout=stream,stderr=subprocess.STDOUT,check=True)
    for file in ("debug/app-debug.apk","androidTest/debug/app-debug-androidTest.apk"):
        subprocess.run([ADB,"install","-r",str(lab/"app/build/outputs/apk"/file)],check=True)


def journey(label, size, rounds):
    name=f"{label}-{size}"
    with (OUT/(name+".txt")).open("xb") as stream:
        subprocess.run([ADB,"shell","am","instrument","-w","-r","-e","class",APP+".data.local.Phase383UiTest",
                        "-e","size",str(size),"-e","rounds",str(rounds),RUNNER],stdout=stream,stderr=subprocess.STDOUT,check=True)
    assert "OK (1 test)" in (OUT/(name+".txt")).read_text(encoding="utf8"),name
    raw=subprocess.check_output([ADB,"exec-out","run-as",APP,"cat","files/phase383-ui.json"])
    (OUT/(name+".json")).write_bytes(raw)
    print(name,"PASS",flush=True)


if __name__=="__main__":
    mode,label,*args=sys.argv[1:]
    if mode=="build":
        build(label,Path("build/phase383-"+label),args[0])
    elif mode=="blocks":
        for i in range(3):
            name=f"block{i}-{label}"
            if not (OUT/(name+"-100000.json")).exists():
                journey(name,100000,13)
    elif mode=="backend":
        # 50k is the only dataset with published backend thresholds.
        path=OUT/(label+".txt")
        with path.open("xb") as stream:
            subprocess.run([ADB,"shell","am","instrument","-w","-r","-e","class",APP+".data.local.Phase38BaselineTest",
                            "-e","phase38","true","-e","phase38Size","50000",RUNNER],stdout=stream,stderr=subprocess.STDOUT,check=True)
        assert "OK (1 test)" in path.read_text(encoding="utf8")
        data = subprocess.check_output([ADB,"exec-out","run-as",APP,"cat","files/phase38-results-50000.json"])
        (OUT/"phase38-results-50000.json").write_bytes(data)
    elif mode=="audit":
        import runpy
        base = Path("benchmarks/results/phase382-20261215")
        target = OUT / label
        target.mkdir()
        for n in SIZES:
            name = f"phase38-results-{n}.json"
            shutil.copyfile(OUT/name if (OUT/name).exists() else base/name,target/name)
        runpy.run_path("scripts/phase38_integrity_audit.py",init_globals={"RESULT_DIR":target})
        for n in SIZES:
            (target/f"phase38-results-{n}.json").unlink()
    elif mode=="run":
        for size in (list(map(int,args[1:])) or SIZES):
            journey(label,size,int(args[0]))
