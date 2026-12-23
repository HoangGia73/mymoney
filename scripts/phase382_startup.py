"""Đo tín hiệu hiển thị và khung dữ liệu trên Activity QA, cùng giao thức Phase 3.8.1."""
import json
import re
import subprocess
import time
from phase382_benchmark import ADB, APP, OUT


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


def measure(size):
    path = OUT / f"startup-{size}.json"
    if path.exists():
        raise FileExistsError(path)
    rows = []
    frame = f"phase38-frames-{size}.json"
    ready = "phase38-ui-ready.json"
    for mode in ("COLD", "WARM"):
        for i in range(33):
            if mode == "COLD":
                adb("am", "force-stop", APP)
            adb("run-as", APP, "rm", "-f", "files/" + ready, "files/" + frame)
            output = adb("am", "start", "-W", "-f", "0x10008000", "-n",
                         APP + "/.Phase38BenchmarkActivity", "--ei", "dataset", str(size))
            data = read_file(ready)
            row = dict(mode=mode, sample=i, warmup=i < 3, am_output=output, **data)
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
        print(mode, "30 + 3", flush=True)


if __name__ == "__main__":
    measure(50000)
