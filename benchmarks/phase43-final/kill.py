from pathlib import Path
import subprocess, time
pkg="com.mymoney.app"
runner=pkg+".test/"+pkg+".data.local.DatabaseTestRunner"
adb=["adb","-s","emulator-5564"]
def call(*args):
    return subprocess.run(adb+list(args),capture_output=True,text=True,timeout=40)
assert call("emu","avd","name").stdout.splitlines()[0]=="MyMoney384QA"
for point in ("before","ledger","decision","after"):
    cmd=["shell","am","instrument","-w","-r","-e","class",pkg+".notification.BankProcessTest","-e","stopAt",point,"-e","step"]
    call("shell","run-as",pkg,"rm","-f","files/qa43-ready")
    proc=subprocess.Popen(adb+cmd+["prepare",runner],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    deadline=time.monotonic()+55
    while time.monotonic()<deadline:
        if call("shell","run-as",pkg,"cat","files/qa43-ready").stdout.strip()==point: break
        if proc.poll() is not None: raise RuntimeError(proc.stdout.read())
        time.sleep(0.2)
    else: raise RuntimeError("No marker")
    pid=call("shell","pidof",pkg).stdout.strip()
    assert pid and call("shell","am","force-stop",pkg).returncode==0
    assert not call("shell","pidof",pkg).stdout.strip()
    proc.communicate(timeout=15)
    result=call(*cmd,"verify",runner)
    assert "OK (1 test)" in result.stdout, result.stdout
    print("PASS",point,"force-stopped PID",pid,"reopen, mapping, pending, replay, ledger, integrity, FK",flush=True)
