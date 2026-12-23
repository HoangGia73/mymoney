from pathlib import Path
import json, hashlib, zipfile, re
root = Path(__file__).resolve().parent
baseline = json.loads((root.parent/'phase385-20261222/source.json').read_text(encoding='utf-8'))
files = {str(p) for p in Path('app/src').rglob('*') if p.is_file()} | set(baseline)
hashes = {k: hashlib.sha256(Path(k).read_bytes()).hexdigest() for k in sorted(files)}
(root/'source.json').write_text(json.dumps(hashes, indent=2), encoding='utf-8')
changes = [k for k in hashes if hashes[k] != baseline.get(k)]
print("Changed or added vs 3.8.5:")
for path in changes:
    print(path)
assert all(not any(part in Path(path).parts for part in ('schemas','finance','repository','database','entity','dao')) for path in changes)
print('PASS existing schemas, engine and persistence sources unchanged')
code = Path('app/src/main/kotlin/com/mymoney/app/notification/BankParser.kt').read_text(encoding='utf-8')
for domain in ['techcombank.com','digibank.vietcombank.com.vn']:
    url,pkg,pin = (root/(domain+'.txt')).read_text().splitlines()
    assert pkg in code and pin.replace(':','') in code
    print('PASS package and digest match reference',domain)
with zipfile.ZipFile('dist/phase42/MyMoney-0.3.0-alpha.8-12-release.apk') as apk:
    assert apk.testzip() is None
    assert not any(name.endswith(('.db','.sqlite','.keystore')) for name in apk.namelist())
    assert any(s.startswith('lib/arm64-v8a/') for s in apk.namelist())
    for name in apk.namelist():
        if name.endswith('.dex'):
            data = apk.read(name)
            assert not any(s in data for s in [b'NotificationInboxTest',b'BankParserTest',b'FinancialQaActivity',b'phase42-test-inbox',b'22222222222222',b'XXXXX.0000000000'])
print('PASS APK integrity, ARM64 library and no checked test markers')
