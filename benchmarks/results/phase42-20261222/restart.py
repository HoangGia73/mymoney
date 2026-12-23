"""Isolated QA AVD only. Observe system binding, not delivery of bank notifications."""
import subprocess,time
serial="emulator-5564"
pkg="com.mymoney.app"
component=pkg+"/.notification.BankNotificationListener"
def adb(*args):
    return subprocess.check_output(["adb","-s",serial,*args],timeout=120).decode(errors="replace").strip()
def sh(*args):
    return adb("shell",*args)
def observe():
    return bool(sh("pidof",pkg)) and "BankNotificationListener" in sh("dumpsys","activity","services",pkg)
def permission():
    return "BankNotificationListener" in sh("settings","get","secure","enabled_notification_listeners")
assert adb("emu","avd","name").splitlines()[0]=="MyMoney384QA"
assert not permission() and "versionCode=12 " in sh("dumpsys","package",pkg)
try:
    sh("cmd","notification","allow_listener",component)
    time.sleep(4)
    assert permission() and observe()
    print("PASS re-grant, listener service present",flush=True)
    sh("input","keyevent","KEYCODE_HOME")
    prior=sh("pidof",pkg)
    sh("am","kill",pkg)
    time.sleep(6)
    current=sh("pidof",pkg)
    print("am kill: old pid",prior,"new pid",current,"service",observe(),flush=True)
    adb("reboot")
    time.sleep(6)
    adb("wait-for-device")
    end=time.monotonic()+210
    while sh("getprop","sys.boot_completed")!="1":
        assert time.monotonic()<end
        time.sleep(2)
    sh("wm","dismiss-keyguard")
    time.sleep(10)
    print("After reboot: permission",permission(),"service",observe(),"installed",bool(sh("pm","path",pkg)),flush=True)
finally:
    sh("cmd","notification","disallow_listener",component)
    for _ in range(20):
        time.sleep(1)
        if not permission():
            break
    assert not permission()
    print("Temporary access revoked",flush=True)
