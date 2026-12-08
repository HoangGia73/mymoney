"""Kills the real instrumented Android process; only phase37-process-recovery.db is seeded."""
import subprocess, time, pathlib, sys
adb=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe')
runner='com.mymoney.app.test/com.mymoney.app.data.local.DatabaseTestRunner'
cls='com.mymoney.app.data.local.ProcessRecoveryTest'
def call(*args):
 return subprocess.run([adb,*args],capture_output=True,text=True)
for committed in ('false','true'):
 call('shell','run-as','com.mymoney.app','rm','-f','files/phase37-ready')
 args=['shell','am','instrument','-w','-r','-e','class',cls,'-e','recoveryPhase','prepare','-e','afterCommit',committed,runner]
 proc=subprocess.Popen([adb,*args],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
 deadline=time.monotonic()+60
 while time.monotonic()<deadline:
  marker=call('shell','run-as','com.mymoney.app','cat','files/phase37-ready')
  if marker.returncode==0 and marker.stdout.strip() in ('before','after'): break
  if proc.poll() is not None: raise RuntimeError(proc.stdout.read())
  time.sleep(.2)
 else: raise RuntimeError('Process did not reach commit marker')
 killed_pid=call('shell','pidof','com.mymoney.app').stdout.strip()
 assert killed_pid, 'Target process absent before kill'
 call('shell','am','force-stop','com.mymoney.app')
 assert not call('shell','pidof','com.mymoney.app').stdout.strip(), 'Target process survived force-stop'
 proc.communicate(timeout=15)
 result=call('shell','am','instrument','-w','-r','-e','class',cls,'-e','recoveryPhase','verify','-e','afterCommit',committed,runner)
 output=pathlib.Path('app/build/reports/phase37-acceptance'); output.mkdir(parents=True,exist_ok=True)
 (output/('process-'+committed+'.txt')).write_text('killed PID='+killed_pid+'\n'+result.stdout+result.stderr,encoding='utf-8')
 if 'OK (1 test)' not in result.stdout: raise RuntimeError(result.stdout+result.stderr)
 print('PASS real process death '+('after' if committed=='true' else 'before')+' commit; reopen + same-ID retry + integrity',flush=True)
