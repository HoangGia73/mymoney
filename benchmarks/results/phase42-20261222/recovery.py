"""Host-side process stop after atomic save, plus temporary permission on the isolated QA emulator."""
import subprocess, time
serial = "emulator-5564"
pkg = "com.mymoney.app"
component = pkg + "/.notification.BankNotificationListener"
runner = pkg + ".test/" + pkg + ".data.local.DatabaseTestRunner"
test = pkg + ".notification.NotificationInboxTest"

def adb(*args):
    return subprocess.run(["adb", "-s", serial, *args], capture_output=True, timeout=60).stdout.decode(errors="replace").strip()

def shell(*args):
    return adb("shell", *args)

def instrument(method, *args):
    output = shell("am", "instrument", "-w", "-e", "class", test+"#"+method, *args, runner)
    assert "OK (1 test)" in output, output[-2200:]
    print("PASS", method, *args, flush=True)

assert adb("emu", "avd", "name").splitlines()[0] == "MyMoney384QA"
assert "DEBUGGABLE" in shell("dumpsys", "package", pkg)
shell("run-as", pkg, "rm", "-f", "files/phase42-ready")
proc = subprocess.Popen(["adb", "-s", serial, "shell", "am", "instrument", "-w", "-e", "class",
    test+"#hostRecovery", "-e", "inboxStep", "prepare", runner], stdout=subprocess.PIPE)
deadline = time.monotonic()+50
while shell("run-as", pkg, "cat", "files/phase42-ready") != chr(1):
    assert time.monotonic() < deadline and proc.poll() is None
    time.sleep(.2)
pid = shell("pidof", pkg)
assert pid
shell("am", "force-stop", pkg)
assert not shell("pidof", pkg)
proc.communicate(timeout=12)
print("Stopped instrumented process after durable save, PID", pid, flush=True)
instrument("hostRecovery", "-e", "inboxStep", "verify")

def granted():
    return "BankNotificationListener" in shell("settings", "get", "secure", "enabled_notification_listeners")
assert not granted()
try:
    shell("cmd", "notification", "allow_listener", component)
    time.sleep(2)
    assert granted()
    instrument("settingsAndPermissionState", "-e", "qaToggle", "true")
finally:
    shell("cmd", "notification", "disallow_listener", component)
    time.sleep(2)
    assert not granted()
instrument("settingsAndPermissionState")
print("PASS temporary QA permission granted, toggle on/off and revoked")
