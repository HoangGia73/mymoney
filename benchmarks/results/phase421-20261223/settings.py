"""Release smoke checks on QA emulator without creating transactions or exporting UI dumps."""
import subprocess, re, time
import xml.etree.ElementTree as ET
pkg = "com.mymoney.app"
component = pkg + "/.notification.BankNotificationListener"
def adb(*args):
    return subprocess.check_output(["adb","-s","emulator-5564",*args],timeout=60)
def sh(*args):
    return adb("shell",*args).decode(errors="replace").strip()
def nodes():
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    root=ET.fromstring(xml[:xml.index(b"</hierarchy>")+12])
    return [n for n in root.iter("node") if n.get("package")==pkg]
def find(label, tap=False, scroll=False):
    for i in range(6):
        for n in nodes():
            if label in n.get("text",""):
                if tap:
                    x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds")))
                    sh("input","tap",str((x+r)//2),str((y+b)//2))
                    time.sleep(.7)
                print("PASS",label,flush=True)
                return
        if scroll and i>=1: sh("input","swipe","450","1480","450","650","380")
        time.sleep(.4)
    raise AssertionError(label)
def grantState():
    return "BankNotificationListener" in sh("settings","get","secure","enabled_notification_listeners")
def grant(enabled):
    sh("cmd","notification","allow_listener" if enabled else "disallow_listener",component)
    for _ in range(25):
        time.sleep(.7)
        if grantState()==enabled: break
    assert grantState()==enabled
def start(*args):
    sh("am","start","-W","-n",pkg+"/.MainActivity",*args)
    time.sleep(1)
def back():
    sh("input","keyevent","KEYCODE_BACK")
    time.sleep(.8)
assert adb("emu","avd","name").splitlines()[0]==b"MyMoney384QA"
assert not grantState()
info=sh("dumpsys","package",pkg)
assert "versionCode=13 " in info and "DEBUGGABLE" not in info
sh("am","force-stop",pkg)
start()
find("Cài đặt",True)
find("Hứng thông báo ngân hàng",True,True)
find("Chưa cấp quyền đọc thông báo")
try:
    grant(True)
    sh("input","keyevent","KEYCODE_HOME")
    start()
    find("Đã cấp quyền đọc thông báo")
    find("Hứng thông báo gốc",True)
    find("Lịch sử thông báo gốc",True,True)
    find("Chưa có bản ghi phù hợp")
    find("Cả hai ngân hàng",True)
    find("Vietcombank",True)
    find("Tất cả trạng thái",True)
    find("Chưa nhận diện",True)
    back()
    find("Hứng bật · Hộp thư tắt",False,True)
    find("Listener đã kết nối",False,True)
    grant(False)
    sh("input","keyevent","KEYCODE_HOME")
    start()
    find("Hứng tắt · Hộp thư tắt",False,True)
finally:
    if grantState(): grant(False)
    assert not grantState()
    print("PASS temporary listener grant removed")
back()
find("Thông báo giao dịch",True,True)
find("Chưa có quyền gửi thông báo")
find("Khi có thu nhập",False,True)
find("Khi có chi tiêu",False,True)
find("Khi chuyển khoản nội bộ",False,True)
find("Hiển thị nội dung tài chính trên màn hình khóa",False,True)
target=["-a",pkg+".OPEN_TRANSACTION","-d","mymoney://transaction/12345678-1234-4321-9876-123456789abc","-f","0x24000000"]
for kind in ("warm","cold"):
    if kind=="cold": sh("am","force-stop",pkg)
    start(*target)
    find("Chi tiết giao dịch")
    find("Giao dịch không còn tồn tại")
    print("PASS",kind,"route with nonexistent synthetic UUID")
    back()
sh("am","force-stop",pkg)
start()
find("Trang chủ")
print("PASS QA Release smoke")
