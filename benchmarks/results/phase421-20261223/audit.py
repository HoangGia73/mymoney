from pathlib import Path
import hashlib,json,zipfile,csv,xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent
base=json.loads((root.parent/'phase42-20261222/source.json').read_text(encoding='utf8'))
files=set(base)|{str(f) for f in Path('app/src').rglob('*') if f.is_file()}
source={k:hashlib.sha256(Path(k).read_bytes()).hexdigest() for k in sorted(files)}
(root/'source.json').write_text(json.dumps(source,indent=2),encoding='utf8')
for name in source:
 if base.get(name)!=source[name]:
  print('changed' if name in base else 'added',name)
  assert not set(Path(name).parts).intersection({'domain','data','schemas','model'})
print('PASS Room, Engine, use cases, repositories unchanged')
with zipfile.ZipFile('app/build/outputs/apk/release/app-release-unsigned.apk') as a, zipfile.ZipFile('dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk') as b:
 assert not b.testzip()
 assert all(a.read(n)==b.read(n) for n in a.namelist())
 assert all(n.startswith('META-INF/') for n in set(b.namelist())-set(a.namelist()))
 assert any(n.startswith('lib/arm64-v8a/') for n in b.namelist())
 assert not any(n.endswith(('.db','.sqlite','.keystore')) for n in b.namelist())
 for n in b.namelist():
  if n.endswith('.dex'):
   data=b.read(n)
   assert not any(marker in data for marker in (b'CaptureAndAlertsTest',b'qa421-inbox',b'qa421-diagnostics',b'FinancialQaActivity',b'BankParserTest',b'22222222222222'))
 print('PASS signed payload, ARM64 and checked QA marker exclusions')
manifest=(root/'manifest.txt').read_text(encoding='utf-8-sig')
assert 'POST_NOTIFICATIONS' in manifest and 'BIND_NOTIFICATION_LISTENER_SERVICE' in manifest
assert 'android.permission.INTERNET' not in manifest and 'android.permission.BIND_ACCESSIBILITY_SERVICE' not in manifest
print('PASS manifest')
counts=[0,0,0,0]
with (root/'units.csv').open('w',encoding='utf8',newline='') as out:
 w=csv.writer(out)
 fields=['tests','failures','errors','skipped']
 w.writerow(['class',*fields])
 for f in Path('app/build/test-results/testDebugUnitTest').glob('TEST-*.xml'):
  elem=ET.parse(f).getroot()
  vals=[int(elem.get(k)) for k in fields]
  w.writerow([elem.get('name'),*vals])
  counts=[x+y for x,y in zip(counts,vals)]
  if '.notification.' in f.name:(root/f.name).write_bytes(f.read_bytes())
print('unit tests, failures, errors, skipped:',counts)
assert counts==[47,0,0,0]
