"""Compare the QA Release before/after install -r on the dedicated emulator; no UI data logged."""
from pathlib import Path
import hashlib
import subprocess
import sys
import xml.etree.ElementTree as ET
import re

pkg="com.mymoney.app"
def adb(*args):
    return subprocess.check_output(["adb","-s","emulator-5564",*args],timeout=60)

def app_info():
    assert adb("emu","avd","name").splitlines()[0]==b"MyMoney384QA"
    dump=adb("shell","dumpsys","package",pkg).decode()
    fields={key:re.search(r"\b"+key+r"=([^\r\n]+)",dump)[1].strip() for key in
            ["firstInstallTime","lastUpdateTime","versionCode","versionName","pkgFlags"]}
    assert "DEBUGGABLE" not in fields["pkgFlags"]
    location=adb("shell","pm","path",pkg).decode().splitlines()[0].split(":",1)[1].strip()
    digest=adb("shell","sha256sum",location).decode().split()[0]
    print(fields, "base.apk",digest,flush=True)
    return fields,digest

def home():
    launch=adb("shell","am","start","-W","-n",pkg+"/.MainActivity").decode()
    assert "Status: ok" in launch
    print(launch.strip(),flush=True)
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    root=ET.fromstring(xml[:xml.index(b"</hierarchy>")+12])
    labels=[n.get("text","") for n in root.iter("node") if n.get("package")==pkg]
    required=["Trang chủ","Ví tiền","Thống kê","Tổng tài sản","Thu nhập","Chi tiêu","Techcombank"]
    assert all(label in labels for label in required)
    amounts=[s for s in labels if re.search(r"\d",s) and ("₫" in s or "đ" in s)]
    print("home loaded, visible currency fields",len(amounts),flush=True)
    return amounts

if __name__=="__main__":
    old,new=map(Path,sys.argv[1:])
    before,installed=app_info()
    assert installed==hashlib.sha256(old.read_bytes()).hexdigest()==hashlib.sha256(new.read_bytes()).hexdigest()
    values=home()
    assert len(values)>=3
    status=adb("install","-r",str(new)).decode()
    print(status.strip(),flush=True)
    assert "Success" in status
    after,updated=app_info()
    assert installed==updated and before["firstInstallTime"]==after["firstInstallTime"]
    assert after["lastUpdateTime"]!=before["lastUpdateTime"]
    assert values==home()
    print("PASS in-place QA reinstall, same first install time, same visible Home amounts")
