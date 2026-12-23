"""Check the listener and settings on the isolated QA AVD only. No bank payloads or device dumps saved."""
import subprocess, time, re
import xml.etree.ElementTree as ET
pkg = "com.mymoney.app"
component = pkg + "/.notification.BankNotificationListener"
def adb(*args):
    return subprocess.check_output(["adb","-s","emulator-5564",*args], timeout=45)
def sh(*args):
    return adb("shell",*args).decode(errors="replace").strip()
def bound():
    return "BankNotificationListener" in sh("dumpsys","activity","services",pkg)
def report(label):
    print(label, "service present =",bound(), "pid present =",bool(sh("pidof",pkg)),flush=True)
def ui():
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    root=ET.fromstring(xml[:xml.index(b"</hierarchy>")+12])
    return [node for node in root.iter("node") if node.get("package")==pkg]
def find(label, tap=False):
    for _ in range(4):
        for n in ui():
            if n.get("text")==label:
                if tap:
                    x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds")))
                    sh("input","tap",str((x+r)//2),str((y+b)//2))
                    time.sleep(.6)
                print("PASS",label,flush=True)
                return
        time.sleep(.5)
    raise AssertionError(label)
def open_app():
    sh("am","start","-W","-n",pkg+"/.MainActivity")
    time.sleep(1)
assert adb("emu","avd","name").splitlines()[0]==b"MyMoney384QA"
assert "BankNotificationListener" not in sh("settings","get","secure","enabled_notification_listeners")
assert "versionCode=12 " in sh("dumpsys","package",pkg)
sh("am","force-stop",pkg)
open_app()
find("Cài đặt",True)
find("Tự động ghi nhận giao dịch",True)
find("Chưa cấp quyền đọc thông báo")
try:
    sh("cmd","notification","allow_listener",component)
    time.sleep(2)
    sh("input","keyevent","KEYCODE_HOME")
    open_app()
    find("Đã cấp quyền đọc thông báo")
    find("Thu nhận thông báo",True)
    find("Đang bật")
    find("Dịch vụ đã kết nối")
    report("foreground")
    sh("input","keyevent","KEYCODE_HOME")
    time.sleep(2)
    report("background")
    sh("input","keyevent","KEYCODE_SLEEP")
    time.sleep(3)
    report("screen off")
    sh("input","keyevent","KEYCODE_WAKEUP")
    sh("wm","dismiss-keyguard")
    open_app()
    find("Mở cài đặt quyền",True)
    for _ in range(20):
        focus=sh("dumpsys","window")
        if any("com.android.settings" in s and "NotificationAccessSettings" in s and "mCurrentFocus" in s for s in focus.splitlines()):
            break
        time.sleep(1)
    else:
        raise AssertionError("NotificationAccessSettings not focused")
    print("PASS permission button opened Android Settings",flush=True)
    sh("input","keyevent","KEYCODE_BACK")
    time.sleep(1)
    for _ in range(3):
        sh("input","keyevent","KEYCODE_BACK")
        time.sleep(.8)
    report("after back")
    print("UI in foreground after back =",any(pkg in s and "mCurrentFocus" in s for s in sh("dumpsys","window").splitlines()),flush=True)
    sh("am","force-stop",pkg)
    time.sleep(2)
    report("after force-stop")
    open_app()
    time.sleep(3)
    report("after relaunch")
finally:
    sh("input","keyevent","KEYCODE_WAKEUP")
    sh("wm","dismiss-keyguard")
    sh("cmd","notification","disallow_listener",component)
    for _ in range(20):
        time.sleep(1)
        if "BankNotificationListener" not in sh("settings","get","secure","enabled_notification_listeners"):
            break
    time.sleep(3)
    assert "BankNotificationListener" not in sh("settings","get","secure","enabled_notification_listeners")
    report("after revoke")
