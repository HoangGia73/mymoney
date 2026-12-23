"""Derive sample summaries from completed protocols. Run with -B from repository root."""
import csv
import json
import math
from pathlib import Path
from statistics import median
import sys
import xml.etree.ElementTree as ET

ROOT = Path(sys.argv[1])
SIZES = {0:900, 1000:1800, 10000:3600}


def rows(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


def save(path, data):
    with (ROOT/path).open("w", newline="", encoding="utf8") as f:
        out = csv.DictWriter(f, fieldnames=list(data[0]))
        out.writeheader()
        out.writerows(data)


def p95(xs):
    return sorted(xs)[math.ceil(.95*len(xs))-1]


def backend():
    old = {(int(r["size"]),r["operation"]):float(r["p95"])
           for r in rows(ROOT.parent/"phase383-personal-20261215/comparison.csv")}
    result = []
    for n in SIZES:
        data = json.loads((ROOT/f"phase38-results-{n}.json").read_text())
        assert data["completed"] and data["before"]==data["after"] and data["before"]["status"]=="PASS"
        assert data["dataset"]==n and len(data["metrics"])==20
        for m in data["metrics"]:
            op, xs = m["operation"], m["samples_ms"]
            assert len(xs)==30
            ref = old[n,op]
            result.append(dict(size=n, operation=op, samples=len(xs), median_ms=median(xs), p95_ms=p95(xs),
                               maximum_ms=max(xs), p95_383_ms=ref, change_pct=100*(p95(xs)/ref-1)))
    save("performance.csv",result)


def junit(folder):
    cases = {}
    for path in folder.glob("*.xml"):
        for test in ET.parse(path).iter("testcase"):
            key = test.get("classname")+"."+test.get("name")
            assert key not in cases
            cases[key] = next((state for state in ["skipped","error","failure"] if test.find(state) is not None),"pass")
    return cases


def regression():
    base = junit(ROOT/"baseline")
    old = junit(ROOT.parent/"phase383-20261215/connected-results") | junit(ROOT.parent/"phase383-20261215/unit-results")
    save("regression.csv",[dict(test=k,phase383=old.get(k,""),baseline=base.get(k,""))
                           for k in sorted(set(old)|set(base))])
    assert old == {k:v for k,v in base.items() if v=="pass"} and len(old)==96
    assert list(base.values()).count("skipped")==7


def stress():
    records, groups, checkpoints = [], [], []
    for n, seconds in SIZES.items():
        directory = ROOT/"software"/f"stress-{n}"
        stopped = (directory/"stop-at.txt").exists()
        if stopped:
            assert "FORCE STOP" in (directory/"exit.txt").read_text(encoding="utf8")
        else:
            assert "OK (1 test)" in (directory/"runner.txt").read_text(encoding="utf8")
        data = [{k:(v if k=="group" else int(v)) for k,v in r.items()} for r in rows(directory/"samples.csv")]
        def first(key):
            return next(r for r in data if r["group"]==key)
        initial, end = first("start"),data[-1] if stopped else first("end")
        runtime = (end["elapsed_ms"]-initial["elapsed_ms"])/1000
        if stopped:
            assert end["group"]=="audit"
        else:
            assert runtime>=seconds and end["tabs"]>=100 and data[-1]["group"]=="after"
        audits = [r for r in data if r["group"]=="audit"]
        assert [r["round"] for r in audits]==list(range(1,end["round"]+1))
        released = [r for r in data if r["group"]=="released"]
        assert [r["retired"] for r in released]==list(range(1,len(released)+1))
        for t in [900,1800,3600]:
            if t>runtime:
                continue
            r = next(r for r in data if r["elapsed_ms"]>=initial["elapsed_ms"]+1000*t)
            checkpoints.append(dict(size=n,target_s=t,actual_s=(r["elapsed_ms"]-initial["elapsed_ms"])/1000,
                                    tabs=r["tabs"],audits=r["round"],pss_kb=r["pss_kb"],rss_kb=r["rss_kb"]))
        records.append(dict(size=n,protocol="STOPPED" if stopped else "PASS",seconds=runtime,tabs=end["tabs"],rounds=len(audits),
                            transfers=len(audits)//3,retired=len(released),
                            cpu_pct=round((end["cpu_ms"]-initial["cpu_ms"])/runtime/10,3),
                            gc=end["gc"]-initial["gc"],alloc_mb=round((end["allocated_bytes"]-initial["allocated_bytes"])/1e6,2),
                            **{k:data[-1][k] for k in ("longest_wait_ms","heartbeat_gap_ms","gaps700","gaps5000")}))
        for name in ("startup","idle_end","wallet","statistics","history","save","edit","delete","audit","background_end","released","after"):
            pairs = [(a,b) for a,b in zip(data,data[1:]) if b["group"]==name]
            if stopped and name=="after":
                continue
            assert pairs
            times = [b["elapsed_ms"]-a["elapsed_ms"] for a,b in pairs]
            cpu = [b["cpu_ms"]-a["cpu_ms"] for a,b in pairs]
            groups.append(dict(size=n,group=name,windows=len(pairs),wall_ms=sum(times),cpu_ms=sum(cpu),
                               cpu_pct=round(100*sum(cpu)/sum(times),3),
                               cpu_peak_window_pct=round(max(100*c/t for c,t in zip(cpu,times)),3),
                               sql_delta=sum(b["sql"]-a["sql"] for a,b in pairs),
                               composition_delta=sum(b["composition"]-a["composition"] for a,b in pairs),
                               pss_median_kb=median(b["pss_kb"] for a,b in pairs),
                               pss_peak_kb=max(b["pss_kb"] for a,b in pairs)))
        for key in ("rss_kb","pss_kb","java_kb","native_kb","fd","threads"):
            records[-1][key+"_idle"]=initial[key]
            records[-1][key+"_peak"]=max(r[key] for r in data)
            records[-1][key+"_after"]=None if stopped else data[-1][key]
            width=max(1,len(released)//4)
            records[-1][key+"_early"]=median(r[key] for r in released[:width])
            records[-1][key+"_late"]=median(r[key] for r in released[-width:])
    save("stress.csv",records)
    save("groups.csv",groups)
    save("checkpoints.csv",checkpoints)


if __name__=="__main__":
    for task in sys.argv[2:] or ["backend","stress","regression"]:
        {"backend":backend,"stress":stress,"regression":regression}[task]()
