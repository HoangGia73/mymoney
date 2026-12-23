"""Đo tín hiệu hiển thị và khung dữ liệu trên Activity QA, cùng giao thức Phase 3.8.1."""
import json
import re
import subprocess
import time
from phase383_lab import ADB, APP, OUT, SIZES
import sys


def adb(*args):
    return subprocess.check_output([ADB, "shell", *args], text=True, encoding="utf8", stderr=subprocess.STDOUT)


def read_file(name):
    deadline = time.monotonic() + 120
    while time.monotonic() < deadline:
        try:
            return json.loads(adb("run-as", APP, "cat", "files/" + name))
        except (subprocess.CalledProcessError, json.JSONDecodeError):
            time.sleep(.2)
    raise TimeoutError(name)


def measure(size, warm_retry=False):
    warmups, count = (3,30) if size == 50000 else (0,3)
    path = OUT / f"startup-{size}.json"
    if warm_retry:
        path = OUT / f"startup-warm-retry-{size}.json"
    if path.exists():
        raise FileExistsError(path)
    rows = []
    frame = f"phase38-frames-{size}.json"
    ready = "phase38-ui-ready.json"
    for mode in ("COLD", "WARM"):
        for i in range(1 if warm_retry and mode=="COLD" else warmups+count):
            if mode == "COLD":
                adb("am", "force-stop", APP)
            adb("run-as", APP, "rm", "-f", "files/" + ready, "files/" + frame)
            output = adb("am", "start", "-W", "-f", "0x10008000", "-n",
                         APP + "/.Phase38BenchmarkActivity", "--ei", "dataset", str(size))
            data = read_file(ready)
            row = dict(mode=mode, sample=i, warmup=i < warmups, am_output=output, **data)
            rows.append(row)
            path.write_text(json.dumps(rows, indent=2, ensure_ascii=False), encoding="utf8")
            assert data["dataset"] == size and "LaunchState: " + mode in output
            if mode == "WARM":
                assert rows[-2]["pid"] == data["pid"]
            row["TotalTime_ms"] = int(re.search(r"TotalTime: (\d+)", output)[1])
            adb("input", "keyevent", "4")
            time.sleep(.5)
            row["frames"] = read_file(frame)
            path.write_text(json.dumps(rows, indent=2, ensure_ascii=False), encoding="utf8")
        print(size, mode, i+1, "samples", flush=True)


if __name__ == "__main__":
    # The lab variant has no production Application initializer.
    manifest = (OUT.parent.parent.parent / "build/phase383-after/app/src/main/AndroidManifest.xml")
    assert 'android:name="android.app.Application"' in manifest.read_text(encoding="utf8")
    from pathlib import Path
    import hashlib
    lab = Path("build/phase383-after/app/build/outputs/apk/debug/app-debug.apk")
    remote = adb("pm","path",APP).strip().removeprefix("package:")
    assert adb("sha256sum",remote).split()[0] == hashlib.sha256(lab.read_bytes()).hexdigest()
    for n in (list(map(int,sys.argv[1:])) or SIZES):
        measure(abs(n), warm_retry=n<0)
