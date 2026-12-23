import subprocess,time,pathlib,json,argparse
parser=argparse.ArgumentParser();parser.add_argument('--kind',choices=['overview','edit'],default='overview');parser.add_argument('--context',choices=['run-as','shell-app'],default='run-as');options=parser.parse_args();kind=options.kind
tag=kind if options.context=='run-as' else kind+'-shell-app'
ADB=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe')
OUT=pathlib.Path('benchmarks/results/phase38-20261208');OUT.mkdir(parents=True,exist_ok=True)
runner='com.mymoney.app.test/com.mymoney.app.data.local.DatabaseTestRunner'
cmd=[ADB,'shell','am','instrument','-w','-r','-e','class','com.mymoney.app.data.local.Phase38CpuWorkloadTest','-e','phase38','true','-e','phase38CpuKind',kind,runner]
work=subprocess.Popen(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8')
time.sleep(8)
r=subprocess.run([ADB,'shell','pidof','com.mymoney.app'],capture_output=True,text=True)
pid=r.stdout.strip().split()[0]
prefix=[ADB,'shell','run-as','com.mymoney.app','simpleperf','record'] if options.context=='run-as' else [ADB,'shell','simpleperf','record','--app','com.mymoney.app']
device_output=f'files/phase38-cpu-{tag}.data' if options.context=='run-as' else f'/data/local/tmp/phase38-cpu-{tag}.data'
record_cmd=prefix+['-p',pid,'-e','cpu-clock','-f','99','--call-graph','dwarf,16384','--duration','20','--size-limit','16M','-o',device_output]
record=subprocess.run(record_cmd,capture_output=True,text=True,encoding='utf-8')
(OUT/f'simpleperf-record-{tag}.txt').write_text(record.stdout+record.stderr,encoding='utf-8')
status={'kind':kind,'context':options.context,'command':record_cmd,'pid':pid,'record_exit':record.returncode,'frequency_hz':99,'duration_seconds':20,'dataset':50000,'baseline_samples_affected':False}
if record.returncode==0:
 read_prefix=[ADB,'exec-out','run-as','com.mymoney.app'] if options.context=='run-as' else [ADB,'exec-out']
 result=subprocess.run(read_prefix+['cat',device_output],capture_output=True,check=True)
 (OUT/f'phase38-cpu-{tag}.data').write_bytes(result.stdout)
 report_prefix=[ADB,'shell','run-as','com.mymoney.app'] if options.context=='run-as' else [ADB,'shell']
 report=subprocess.run(report_prefix+['simpleperf','report','-i',device_output,'--sort','symbol'],capture_output=True,text=True,encoding='utf-8')
 (OUT/f'simpleperf-report-{tag}.txt').write_text(report.stdout+report.stderr,encoding='utf-8');status['report_exit']=report.returncode
output,_=work.communicate(timeout=90)
(OUT/f'cpu-workload-{tag}.txt').write_text(output,encoding='utf-8')
status['workload_pass']='OK (1 test)' in output
(OUT/f'cpu-profile-status-{tag}.json').write_text(json.dumps(status,indent=2),encoding='utf-8')
assert status['workload_pass'],output
print(status,flush=True)
