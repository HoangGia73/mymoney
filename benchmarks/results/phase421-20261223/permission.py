"""Run the same isolated test with the Android send permission granted and denied on QA only."""
import subprocess,time
def adb(*args):
    return subprocess.check_output(["adb","-s","emulator-5564",*args],timeout=120).decode(errors="replace").strip()
def sh(*args):
    return adb("shell",*args)
pkg="com.mymoney.app"
perm="android.permission.POST_NOTIFICATIONS"
assert adb("emu","avd","name").splitlines()[0]=="MyMoney384QA"
info=sh("dumpsys","package",pkg)
assert "versionCode=13 " in info and "DEBUGGABLE" in info
assert perm+": granted=true" not in info
try:
    for granted in (True,False):
        sh("pm","grant" if granted else "revoke",pkg,perm)
        time.sleep(1)
        assert (perm+": granted=true" in sh("dumpsys","package",pkg)) == granted
        print("POST_NOTIFICATIONS granted",granted,flush=True)
        out=sh("am","instrument","-w","-e","class",pkg+".notification.CaptureAndAlertsTest#transactionNotifications",
            "-e","alertsAllowed",str(granted).lower(),pkg+".test/"+pkg+".data.local.DatabaseTestRunner")
        print(out,flush=True)
        assert "OK (1 test)" in out
finally:
    sh("pm","revoke",pkg,perm)
    assert perm+": granted=true" not in sh("dumpsys","package",pkg)
    print("QA send permission revoked")
