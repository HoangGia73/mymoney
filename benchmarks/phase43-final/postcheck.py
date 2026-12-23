"""Only run on the ephemeral read-only MyMoney384QA AVD, port 5564."""
from pathlib import Path
import subprocess,sys
out=Path(__file__).parent
def run(*argv, dest=None):
    r=subprocess.run(argv, stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=180)
    if dest: (out/dest).write_bytes(r.stdout)
    r.check_returncode()
    return r.stdout
def adb(*argv,**kw):
    return run("adb","-s","emulator-5564",*argv,**kw)
pkg="com.mymoney.app"
assert adb("emu","avd","name").splitlines()[0]==b"MyMoney384QA"
assert len(run("adb","devices").strip().splitlines())==2
runner=pkg+".test/"+pkg+".data.local.DatabaseTestRunner"
permission="android.permission.POST_NOTIFICATIONS"
def granted():
    return b"android.permission.POST_NOTIFICATIONS: granted=true" in adb("shell","dumpsys","package",pkg)
def change(allow):
    adb("shell","pm","grant" if allow else "revoke",pkg,permission)
    assert granted()==allow
saved=granted()
try:
    for allow in (True,False):
        change(allow)
        cases=",".join([pkg+".notification.BankImportTest#androidAlertsRespectPermissionAndNoReplay",
                        pkg+".notification.CaptureAndAlertsTest#transactionNotifications"])
        result=adb("shell","am","instrument","-w","-r","-e","class",cases,"-e","alertsAllowed",
                   str(allow).lower(),runner,dest="permission-"+str(allow)+".txt")
        assert b"OK (2 tests)" in result, result[-1000:]
        print("PASS POST_NOTIFICATIONS",allow,"manual and bank import",flush=True)
finally:
    change(saved)
run(sys.executable,str(out/"kill.py"),dest="kill.txt")
print("PASS host 4.3",flush=True)
run(sys.executable,"scripts/phase37_recovery.py",dest="phase37.txt")
print("PASS host 3.7",flush=True)
for path in Path("app/build/reports/phase37-acceptance").glob("process-*.txt"):
    (out/path.name).write_bytes(path.read_bytes())
lines=adb("logcat","-b","events","-d","-s","am_crash:I","am_anr:I").splitlines()
events=[l for l in lines if pkg.encode() in l]
print("Current emulator event buffer am_crash/am_anr for package:",len(events))
assert not events
