"""Exercise an installed APK via the Android UI on the disposable QA AVD only."""
import re
import time
from xml.etree import ElementTree
from phase384 import APP, adb, guard

ACTIVITY = APP + "/.MainActivity"


def shell(*args):
    return adb("shell", *map(str, args)).decode("utf8").strip()


def ui():
    path = "/sdcard/phase384-ui.xml"
    for _ in range(3):
        if "dumped" in shell("uiautomator","dump",path):
            root = ElementTree.fromstring(adb("exec-out","cat",path))
            shell("rm","-f",path)
            return list(root.iter("node"))
    raise RuntimeError("No UI hierarchy")


def find(label, *, scroll=False, index=-1):
    for i in range(4):
        matches = [x for x in ui() if label in (x.get("text"), x.get("content-desc"))]
        if matches:
            return matches[index]
        if scroll and i<3:
            shell("input","swipe",520,1680,520,550,380)
    raise RuntimeError("Missing "+label)


def click(node):
    x,y,u,v = map(int,re.findall(r"\d+",node.get("bounds")))
    assert node.get("enabled")=="true" and u>x and v>y
    shell("input","tap",(x+u)//2,(y+v)//2)


def tap(label, scroll=False):
    click(find(label,scroll=scroll))
    print("tap",label,flush=True)


def amount(value):
    fields = [x for x in ui() if x.get("class")=="android.widget.EditText"]
    click(fields[0])
    time.sleep(.6)
    shell("input","keyevent","123",*(["67"]*10))
    shell("input","text",str(value))
    time.sleep(.5)
    if "mInputShown=true" in shell("dumpsys","input_method"):
        shell("input","keyevent","4")


def check(label, *values):
    find(label)
    labels = [n.get("text","").replace("\xa0"," ").strip() for n in ui()]
    for v in values:
        assert f"{v} ₫" in labels, "Expected displayed value missing on "+label
    print("verified",label,"money_fields",len(values),flush=True)


def launch(*flags):
    result = shell("am","start","-W",*flags,"-n",ACTIVITY)
    print(result,"PID",shell("pidof",APP),flush=True)
    assert "Status: ok" in result


def startup():
    shell("am","force-stop",APP)
    launch()
    find("Tổng tài sản")
    pid = shell("pidof",APP)
    shell("input","keyevent","3")
    time.sleep(2)
    launch()
    assert pid==shell("pidof",APP)
    find("Tổng tài sản")
    launch("-f","0x10008000")
    find("Tổng tài sản")
    assert pid==shell("pidof",APP)


def lifecycle():
    pid = shell("pidof",APP)
    for _ in range(3):
        shell("input","keyevent","3")
        time.sleep(1)
        shell("input","keyevent","187")
        time.sleep(2)
        print(shell("dumpsys","window","windows").split("mCurrentFocus=")[-1].splitlines()[0])
        shell("input","tap",540,1120)
        find("Tổng tài sản")
        assert shell("pidof",APP)==pid
    print("Home/Recents x3 PASS")
    try:
        shell("wm","user-rotation","lock","1")
        time.sleep(2)
        print(shell("dumpsys","input").partition("SurfaceOrientation:")[2][:3])
        find("Tổng tài sản")
    finally:
        shell("wm","user-rotation","free")
    time.sleep(2)
    find("Tổng tài sản")
    shell("input","keyevent","223")
    time.sleep(3)
    print([s for s in shell("dumpsys","power").splitlines() if "mWakefulness=" in s][:1])
    shell("input","keyevent","224")
    time.sleep(1)
    shell("wm","dismiss-keyguard")
    time.sleep(1)
    find("Tổng tài sản")
    print("screen sleep/wake, return PASS")


def income():
    tap("Thêm")
    tap("Thu nhập")
    amount(71)
    tap("Chọn tài khoản")
    tap("Techcombank")
    tap("Chọn danh mục")
    tap("Lương")
    tap("Lưu giao dịch")
    find("Lịch sử giao dịch")
    tap("Trang chủ")
    check("Tổng tài sản",71)


def edit():
    tap("Thêm")
    shell("input","keyevent","4")
    tap("Xem tất cả",True)
    tap("Lương",True)
    tap("Chỉnh sửa",True)
    amount(83)
    tap("Lưu giao dịch")
    check("Chi tiết giao dịch",83)
    tap("Trang chủ")
    check("Tổng tài sản",83)


def transfer():
    tap("Thêm")
    tap("Chuyển tiền")
    amount(13)
    tap("Tài khoản nguồn")
    tap("Techcombank")
    tap("Tài khoản đích")
    tap("Techcombank tích lũy")
    tap("Lưu giao dịch")
    find("Lịch sử giao dịch")
    tap("Thống kê")
    check("Chênh lệch thu chi",83,0)
    tap("Ví tiền")
    check("Tổng số dư",83,70)
    tap("Techcombank")
    check("Số dư khả dụng",70)
    shell("input","keyevent","4")
    tap("Cài đặt")
    find("Giao diện")
    tap("Trang chủ")
    check("Tổng tài sản",83)


if __name__=="__main__":
    import sys
    guard()
    for key in sys.argv[1:]:
        {"startup":startup,"lifecycle":lifecycle,"income":income,"edit":edit,"transfer":transfer}[key]()
