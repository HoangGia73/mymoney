"""Chạy trên emulator QA đã chọn, giữ riêng toàn bộ dữ liệu Phase 3.8.1."""
import json
import pathlib
import subprocess
import sys

OUT = pathlib.Path("benchmarks/results/phase382-20261215")
OUT.mkdir(exist_ok=True, parents=True)
ADB = str(pathlib.Path.home() / "AppData/Local/Android/Sdk/platform-tools/adb.exe")
APP = "com.mymoney.app"
RUNNER = APP + ".test/" + APP + ".data.local.DatabaseTestRunner"
SIZES = (0, 1000, 10000, 50000, 100000)


def run(name, *args):
    path = OUT / (name + ".txt")
    if path.exists():
        raise FileExistsError(path)
    with path.open("wb") as log:
        subprocess.run([ADB, *args], stdout=log, stderr=subprocess.STDOUT, check=True)
    return path.read_text(encoding="utf8")


def protocol(name, files):
    output = run(name, "shell", "am", "instrument", "-w", "-r", "-e", "class",
                 APP + ".data.local." + name, "-e", "phase38", "true", RUNNER)
    if "OK (1 test)" not in output:
        raise RuntimeError(output[-2000:])
    for file in files:
        data = subprocess.check_output([ADB, "exec-out", "run-as", APP, "cat", "files/" + file])
        json.loads(data)
        (OUT / file).write_bytes(data)
    print(name, "PASS", flush=True)


if __name__ == "__main__":
    steps = sys.argv[1:] or ["install", "backend", "plans", "detail", "audit"]
    if "install" in steps:
        for index, path in enumerate(["debug/app-debug.apk", "androidTest/debug/app-debug-androidTest.apk"]):
            assert "Success" in run("install-" + str(index), "install", "-r", "app/build/outputs/apk/" + path)
        run("device", "shell", "getprop ro.build.fingerprint; getprop ro.build.version.sdk; wm size; wm density; cat /proc/meminfo | head -1; nproc")
        run("avd", "emu", "avd", "name")
    if "backend" in steps:
        protocol("Phase38BaselineTest", [f"phase38-results-{n}.json" for n in SIZES])
    if "resume100k" in steps:
        result = run("resume100k", "shell", "am", "instrument", "-w", "-r", "-e", "class",
                     APP + ".data.local.Phase38BaselineTest", "-e", "phase38", "true",
                     "-e", "phase38Size", "100000", RUNNER)
        assert "OK (1 test)" in result, result[-1500:]
        name = "phase38-results-100000.json"
        data = subprocess.check_output([ADB, "exec-out", "run-as", APP, "cat", "files/" + name])
        assert json.loads(data)["completed"]
        (OUT / name).write_bytes(data)
    if "plans" in steps:
        protocol("Phase38QueryAuditTest", ["phase38-extra-query-plans.json"])
    if "detail" in steps:
        protocol("Phase38AccountDetailBenchmarkTest", [f"phase38-account-detail-{n}.json" for n in SIZES])
    if "audit" in steps:
        import runpy
        runpy.run_path("scripts/phase38_integrity_audit.py", init_globals={"RESULT_DIR": OUT})
