"""Release handoff audit. Does not build, run tests, open any wallet or read keys."""
import csv, hashlib, json, re, struct, xml.etree.ElementTree as ET, zipfile
from pathlib import Path

out = Path(__file__).parent
apk = Path("dist/phase43/MyMoney-0.3.0-alpha.10-14-release.apk")
previous = [Path("dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk"),
            Path("dist/branding/MyMoney-0.3.0-alpha.9-13-icon-release.apk")]
def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def report(path):
    data = path.read_bytes()
    return data.decode("utf-16" if data.startswith(b"\xff\xfe") else "utf-8-sig")

base = json.loads((out.parent/"phase421-20261223/source.json").read_text(encoding="utf8"))
current = {str(f):sha(f) for d in ("app/src/main","app/schemas") for f in sorted(Path(d).rglob("*")) if f.is_file()}
current["app\\build.gradle.kts"] = sha(Path("app/build.gradle.kts"))
(out/"release-source.json").write_text(json.dumps(current, indent=2),encoding="utf8")
core = [k for k in base if "\\main\\" in k and ("\\domain\\finance\\" in k or k.endswith("\\FinancialRepository.kt"))]
assert any(k.endswith("\\FinancialEngine.kt") for k in core)
assert all(current[k] == base[k] for k in core)
print("PASS byte-identical domain/finance and FinancialRepository vs alpha.9:",len(core),"files")
for k in core: print(current[k], k)
for version in (1,2,3):
    k = str(next(Path("app/schemas").rglob(f"{version}.json")))
    assert current[k] == base[k]
def tables(v):
    return json.loads(next(Path("app/schemas").rglob(f"{v}.json")).read_text())["database"]["entities"]
assert tables(3)==[e for e in tables(4) if e["tableName"]!="bank_account_mappings"] and len(tables(4))==7
print("PASS Room schemas 1-3 unchanged; v4 retains every v3 entity definition")
signatures = [report(out/(p.name+".txt")) for p in previous] + [report(out/"signature.txt")]
for sig in signatures:
    assert "Number of signers: 1" in sig and "v2): true" in sig and "v3): true" in sig
    assert re.search(r"certificate SHA-256 digest: (\w+)",sig)[1]=="a28b1015292ce31201cc937fba6d411b3d22f3bf1fa7eb8786c1827793ef8c48"
print("PASS same single certificate and signature schemes v2/v3 for both alpha.9 variants and alpha.10")
for p in previous+[apk]: print("SHA-256",sha(p),p)
assert sha(apk).upper() in report(out/"release-info.txt")
manifest=report(out/"manifest.txt")
assert "android.permission.INTERNET" not in manifest and "android:debuggable" not in manifest
assert "BIND_NOTIFICATION_LISTENER_SERVICE" in manifest and "android.permission.POST_NOTIFICATIONS" in manifest
print("PASS no INTERNET or debuggable manifest flag")
with zipfile.ZipFile(apk) as signed, zipfile.ZipFile("app/build/outputs/apk/release/app-release-unsigned.apk") as raw:
    assert not signed.testzip()
    assert all(raw.read(n)==signed.read(n) for n in raw.namelist())
    assert all(n.startswith("META-INF/") for n in set(signed.namelist())-set(raw.namelist()))
    assert not any(n.endswith((".db",".sqlite",".keystore",".jks")) for n in signed.namelist())
    for n in signed.namelist():
        if n.endswith(".dex"):
            data=signed.read(n)
            assert not any(marker in data for marker in (b"ReleaseMappingUpgradeTest", b"BankMappingIntegrationTest",
              b"FinancialQaActivity",b"qa-bank-mapping-inbox",b"qa-link-actions",b"0011112222",b"0011223344"))
    print("PASS unsigned and signed payload match; no checked fixture markers or key/database files")
    arm=[n for n in signed.namelist() if n.startswith("lib/arm64-v8a/") and n.endswith(".so")]
    assert arm
    for n in arm:
        b=signed.read(n)
        assert b[:6]==b"\x7fELF\x02\x01" and struct.unpack_from("<H",b,18)[0]==183
        off=struct.unpack_from("<Q",b,32)[0]
        size,num=struct.unpack_from("<HH",b,54)
        headers=[struct.unpack_from("<IIQQQQQQ",b,off+i*size) for i in range(num)]
        loads=[h for h in headers if h[0]==1]
        assert loads and all(h[7]>=16384 and h[2]%16384==h[3]%16384 for h in loads)
        print("PASS AArch64 ELF64 load segments aligned >=16KiB:",n)
counts=[0]*4
with (out/"prior-unit.csv").open("w",newline="",encoding="utf8") as w:
    fields=["tests","failures","errors","skipped"]
    writer=csv.writer(w)
    writer.writerow(["suite"]+fields)
    for xml in sorted(Path("app/build/test-results/testDebugUnitTest").glob("TEST-*.xml")):
        suite=ET.parse(xml).getroot()
        row=[int(suite.get(k,0)) for k in fields]
        writer.writerow([suite.get("name")]+row)
        counts=[a+b for a,b in zip(counts,row)]
assert counts==[49,0,0,0]
suites=ET.parse(out/"prior-instrumentation.xml").getroot().findall("testsuite")
assert [sum(int(s.get(k,0)) for s in suites) for k in fields]==[29,0,0,0]
print("Prior XML evidence only: 49 JVM and 29 Android tests passed, not rerun.")
(out/"SHA256SUMS.txt").write_text(sha(apk)+"  "+apk.name+"\n", encoding="ascii")
