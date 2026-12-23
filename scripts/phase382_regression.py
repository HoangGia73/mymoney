"""Tách các giao thức có tham số khỏi suite thông thường, lưu XML và log nguyên bản."""
import pathlib
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from phase382_benchmark import OUT

ROOT = pathlib.Path.cwd()
BUILD = ROOT / "app/build"
GRADLE = str(ROOT / "gradlew.bat")
SDK = pathlib.Path.home() / "AppData/Local/Android/Sdk"
PROTOCOLS = ["ProcessRecoveryTest", "Phase38BaselineTest", "Phase38UiAuditTest", "Phase38QueryAuditTest",
             "Phase38AccountDetailBenchmarkTest", "Phase38ComponentProfileTest", "Phase38CpuWorkloadTest"]
EXCLUDE = ",".join("com.mymoney.app.data.local." + cls for cls in PROTOCOLS)


def log(name, *cmd):
    print(name, flush=True)
    with (OUT / (name + ".txt")).open("xb") as f:
        subprocess.run(cmd, stdout=f, stderr=subprocess.STDOUT, check=True)


def results(name, directory):
    folder = OUT / name
    folder.mkdir()
    for index, file in enumerate(directory.rglob("TEST-*.xml")):
        shutil.copyfile(file, folder / f"{index}-{file.name}")
    tests = [case for file in folder.glob("*.xml") for case in ET.parse(file).iter("testcase")]
    assert tests
    print(name, len(tests), "failed/skipped", sum(any(t.find(k) is not None for k in ("failure","error","skipped")) for t in tests), flush=True)


steps = sys.argv[1:] or ["clean", "connected", "recovery"]
if "clean" in steps:
    log("clean-build", GRADLE, "clean", "assembleDebug", "lintDebug", "testDebugUnitTest", "--max-workers=1", "--no-daemon")
    log("apk-badging", str(SDK / "build-tools/37.0.0/aapt.exe"), "dump", "badging",
        str(BUILD / "outputs/apk/debug/app-debug.apk"))
    results("unit-results", BUILD / "test-results/testDebugUnitTest")
    shutil.copyfile(BUILD / "reports/lint-results-debug.txt", OUT / "lint.txt")
if "connected" in steps:
    try:
        log("connected", GRADLE, "connectedDebugAndroidTest", "-Pandroid.testInstrumentationRunnerArguments.notClass=" + EXCLUDE,
            "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true", "--no-daemon", "--max-workers=1")
    finally:
        folder = BUILD / "outputs/androidTest-results/connected"
        if list(folder.rglob("TEST-*.xml")):
            results("connected-results", folder)
if "recovery" in steps:
    log("recovery", sys.executable, "scripts/phase37_recovery.py")
    for file in (BUILD / "reports/phase37-acceptance").glob("process-*.txt"):
        shutil.copyfile(file, OUT / file.name)
