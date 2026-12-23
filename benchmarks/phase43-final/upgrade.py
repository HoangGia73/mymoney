"""Run from repo root against an ephemeral -read-only MyMoney384QA API 37 emulator, port 5564."""
from pathlib import Path
import hashlib, re, runpy, sys, time, uuid, xml.etree.ElementTree as ET

root = Path(__file__).parent
qa = runpy.run_path("benchmarks/results/phase385-20261222/apk/update_check.py")
adb, info, pkg = qa["adb"], qa["app_info"], qa["pkg"]
original = Path("dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk")
icon = Path("dist/branding/MyMoney-0.3.0-alpha.9-13-icon-release.apk")
new = Path("dist/phase43/MyMoney-0.3.0-alpha.11-15-release.apk")
test = Path("app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
wallets = ["Techcombank", "Techcombank tích lũy", "Vietcombank", "Tiền mặt"]
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def view(*required):
    for attempt in range(4):
        xml = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        if b"</hierarchy>" not in xml: continue
        nodes = ET.fromstring(xml[:xml.index(b"</hierarchy>")+12])
        fields = [(n.get("text"), n.get("bounds")) for n in nodes.iter("node")
                  if n.get("package") == pkg and n.get("text")]
        if set(required) <= {x for x, _ in fields}: return fields
    raise RuntimeError("Screen not ready: " + str(required))

def tap(fields, label):
    coord = next(b for x, b in fields if x == label)
    x1,y1,x2,y2 = map(int, re.findall(r"\d+",coord))
    adb("shell","input","tap",str((x1+x2)//2),str((y1+y2)//2))

def values(fields):
    return [x for x, _ in fields]

def money(fields):
    return [x for x,_ in fields if re.search(r"\d",x) and ("₫" in x or "đ" in x)]

def snapshot(v4):
    # Compare UI contents in memory. Never write a UI dump or any financial values.
    adb("shell","am","force-stop",pkg)
    assert b"Status: ok" in adb("shell","am","start","-W","-n",pkg+"/.MainActivity")
    home = view("Tổng tài sản","Thu nhập","Chi tiêu","Xem tất cả","Ví tiền")
    assert len(money(home)) >= 3
    tap(home,"Xem tất cả")
    history = view("Lịch sử giao dịch","Ví tiền")
    assert "Chưa có giao dịch" in values(history) or money(history)
    tap(history,"Ví tiền")
    listing = view("Tổng số dư", *wallets)
    assert len(money(listing)) >= 5
    print("Home amounts:",len(money(home)), "wallet amounts:",len(money(listing)),
          "history empty:", "Chưa có giao dịch" in values(history),flush=True)
    detail = []
    for name in wallets:
        tap(listing, name)
        fields = view("Chi tiết tài khoản","Số dư khả dụng","Số dư ban đầu","Ngày bắt đầu",
                      "Chi tiêu kỳ hiện tại","Lịch sử giao dịch",name)
        labels = values(fields)
        assert len(money(fields)) >= 4
        assert ("Liên kết ngân hàng" in labels) == (v4 and name != "Tiền mặt")
        assert ("Chưa liên kết" in labels) == (v4 and name != "Tiền mặt")
        detail.append((labels[:labels.index("Chỉnh sửa")],labels[labels.index("Lịch sử giao dịch"):]))
        adb("shell","input","keyevent","KEYCODE_BACK")
        listing = view("Tổng số dư", *wallets)
    print("Inspected four wallet summaries, openings, dates, cycle totals, histories and mapping visibility",flush=True)
    return money(home),values(history),values(listing),detail

def fixture(stage,session):
    args = ["shell","am","instrument","-w","-r","-e","class",pkg+".data.local.ReleaseMappingUpgradeTest",
            "-e","mappingUpgrade",stage,"-e","mappingRun",session,"-e","linked",str(version==4).lower(),pkg+".test/"+pkg+".data.local.DatabaseTestRunner"]
    result = adb(*args).decode(errors="replace")
    for line in result.splitlines():
        if "qa_" in line or "OK (1 test)" in line: print(line,flush=True)
    if "OK (1 test)" not in result:
        print(*[line for line in result.splitlines() if "Exception" in line or "Error" in line or
                 "ReleaseMappingUpgradeTest.kt" in line][:8],sep="\n")
        raise RuntimeError("Separate QA DB check failed")
    assert "qa_version="+(str(version) if stage=="prepare" else "5") in result
    return re.search(r"qa_snapshot=([^\r\n]+)",result)[1]

if __name__ == "__main__":
    version = int(sys.argv[1])
    assert version in (3,4)
    old = icon if version == 3 else Path("dist/phase43/MyMoney-0.3.0-alpha.10-14-release.apk")
    assert adb("emu","avd","name").splitlines()[0] == b"MyMoney384QA"
    assert adb("shell","getprop","sys.boot_completed").strip() == b"1"
    assert adb("shell","getprop","ro.build.version.sdk").strip() == b"37"
    adb("shell","wm","density","280")
    adb("shell","input","keyevent","82")
    assert new.exists()
    resume = "--prepared-device" in sys.argv
    if version==4 and not resume:
        assert b"Success" in adb("install","-r",str(old))
    before,installed=info()
    assert installed==digest(old) and before["versionCode"].startswith(str(version+10)+" ")
    print(before,installed,flush=True)
    session=str(uuid.uuid4())
    if not resume:
        assert b"Success" in adb("install","-r",str(test))
    else:
        import csv
        with (root/"build-hashes.csv").open(encoding="utf-8-sig") as f:
            record=next(r for r in csv.DictReader(f) if r["Path"].endswith(test.name))
        path=adb("shell","pm","path",pkg+".test").decode().splitlines()[0].split(":",1)[1].strip()
        assert adb("shell","sha256sum",path).decode().split()[0].upper()==record["Hash"]
        print("Verified installed instrumentation SHA-256",record["Hash"],flush=True)
    proof=fixture("prepare",session)
    data=snapshot(version==4)
    print("Updating in place via adb install -r",flush=True)
    assert b"Success" in adb("install","-r",str(new))
    after,updated=info()
    assert updated==digest(new) and after["versionName"]=="0.3.0-alpha.11" and after["versionCode"].startswith("15 ")
    assert before["firstInstallTime"]==after["firstInstallTime"] and before["lastUpdateTime"]!=after["lastUpdateTime"]
    assert proof==fixture("verify",session)
    print("PASS all six QA tables, schema objects, ordered history, balances, integrity and mapping check",flush=True)
    current=snapshot(True)
    for label,x,y in zip(("Home", "History","Wallet list","Wallet details"),data,current):
        assert x==y, label + " differs"
        print("PASS",label,flush=True)
    screen=view("Ví tiền","Cài đặt")
    tap(screen,"Cài đặt")
    screen=view("Tự động ghi nhận giao dịch")
    tap(screen,"Tự động ghi nhận giao dịch")
    screen=view("Giao dịch chờ xác nhận · 0")
    tap(screen,"Giao dịch chờ xác nhận · 0")
    screen=view("Giao dịch chờ xác nhận","Không còn giao dịch chờ xác nhận.","Lịch sử xử lý  ›")
    tap(screen,"Lịch sử xử lý  ›")
    view("Lịch sử xử lý","Chưa xử lý giao dịch nào.")
    print("PASS release pending count, empty queue and empty import history",flush=True)
    events=adb("logcat","-b","events","-d","-s","am_crash:I","am_anr:I")
    assert pkg.encode() not in events
    print("No app crash or ANR in current events buffer",flush=True)
    print("PASS signed Release",version+10,"-> 15, firstInstallTime unchanged, no uninstall or data clear",flush=True)
