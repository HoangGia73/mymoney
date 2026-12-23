"""Isolated MyMoney384QA emulator. Keep the financial values in memory only."""
from pathlib import Path
import hashlib
import runpy
import time

qa = runpy.run_path("benchmarks/results/phase385-20261222/apk/update_check.py")
old, new = Path("dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk"), Path("dist/branding/MyMoney-0.3.0-alpha.9-13-icon-release.apk")
before, installed = qa["app_info"]()
assert installed == hashlib.sha256(old.read_bytes()).hexdigest()
assert before["versionName"] == "0.3.0-alpha.9"
values = qa["home"]()
assert len(values) >= 3
assert b"Success" in qa["adb"]("install", "-r", str(new))
after, updated = qa["app_info"]()
assert after["versionName"] == "0.3.0-alpha.9"
assert after["versionCode"].startswith("13 ")
assert updated == hashlib.sha256(new.read_bytes()).hexdigest()
assert before["firstInstallTime"] == after["firstInstallTime"]
assert before["lastUpdateTime"] != after["lastUpdateTime"]
time.sleep(2)
assert values == qa["home"]()
print("PASS release upgrade 13 to 13 (new icon); identical visible values and installation time")
