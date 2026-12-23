import pathlib,subprocess,json
ADB=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe');out=pathlib.Path('benchmarks/results/phase38-20261208')
r=subprocess.run([ADB,'shell','run-as','com.mymoney.app','ls','files'],capture_output=True,text=True,encoding='utf-8',check=True)
for name in r.stdout.splitlines():
 if name.startswith('phase38-') and name.endswith('.json'):
  raw=subprocess.check_output([ADB,'exec-out','run-as','com.mymoney.app','cat','files/'+name])
  value=json.loads(raw);(out/name).write_text(json.dumps(value,ensure_ascii=False,indent=2),encoding='utf-8')
print('QA JSON pulled',len(list(out.glob('phase38-*.json'))))
