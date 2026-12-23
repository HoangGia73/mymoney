"""Print one row per cycleStress run. Raw inputs are never overwritten."""
import csv
import math
from pathlib import Path
import re
import sys


def read_table(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        return [{k: v if k in ("group", "result") else int(v) for k, v in r.items()}
                for r in csv.DictReader(f)]


def summarize(folder):
    samples = read_table(folder / "samples.csv")
    actions = read_table(folder / "switches.csv")
    completed = "OK (1 test)" in (folder / "runner.txt").read_text(encoding="utf8")
    first = samples[0]
    end = next(r for r in samples if r["group"] == "end") if completed else samples[-1]
    active = samples[:samples.index(end)+1]
    duration = end["elapsed_ms"] - first["elapsed_ms"]
    groups = [s["group"] for s in samples]
    assert first["group"] == "start"
    if completed:
        assert duration >= 600000 and groups[-1] == "verified"
        assert groups.count("background") == groups.count("resumed") == groups.count("burst") == 10
        assert groups.count("save") == groups.count("edit") == groups.count("delete") == groups.count("audit")
        assert len(actions) == 50
    for i in range(len(actions)//5):
        block = actions[i*5:i*5+5]
        assert [a["index"] for a in block] == [1,2,3,1,0]
        assert [a["result"] for a in block] == ["verified"]*3 + ["loading","verified"]
        assert all(a["batch"] == i+1 for a in block)
        assert block[4]["cancelled"] > block[3]["cancelled"]

    def delta(key):
        return end[key] - first[key]

    log = (folder / "logcat.txt").read_text(encoding="utf8", errors="replace")
    pid = re.search(r"\s(\d+)\s+\d+\s+I TestRunner:\s+started: cycleStress",log)[1]
    adb = (folder / "adb.txt").read_text(encoding="utf8")
    result = dict(run=folder.name, runner="OK" if completed else "FAIL_PARTIAL",
                  pid=pid, sampled_seconds=duration/1000, tabs=delta("tabs"),
                  rounds=groups.count("audit"), resumes=groups.count("resumed"),
                  switches=len(actions), verified=sum(a["result"]=="verified" for a in actions),
                  loading=sum(a["result"]=="loading" for a in actions),
                  superseded=len(actions)//5,
                  sql=delta("sql"), main_sql=actions[-1]["main_sql"],
                  cancelled=actions[-1]["cancelled"], commits=actions[-1]["stats_commits"],
                  draws=actions[-1]["chart_draws"], cpu_pct=round(100*delta("cpu_ms")/duration,2),
                  start_gap_ms=first["heartbeat_gap_ms"], max_gap_ms=end["heartbeat_gap_ms"],
                  gaps700=delta("gaps700"), gaps5000=delta("gaps5000"), longest_wait_ms=end["longest_wait_ms"],
                  anr=len(re.findall(r"(?:am_anr|ANR in).*com\.mymoney\.app", log)),
                  crash=len(re.findall(r"am_crash.*com\.mymoney\.app", log)),
                  fatal=len(re.findall(rf"\s{pid}\s+\d+.*FATAL EXCEPTION",log)),
                  sync_timeout=len(re.findall(rf"\s{pid}\s+\d+.*SurfaceSyncGroup.*Failed",log)))
    for group, indices in [("normal",[1,2,3]), ("return",[0])]:
        times = sorted(a["action_ms"] for a in actions if a["index"] in indices and a["result"]=="verified")
        for q in (50,95,100):
            result[f"{group}_p{q}_ms"] = times[math.ceil(q*len(times)/100)-1]
    for key in ("pss_kb", "rss_kb", "java_kb", "native_kb"):
        result[key+"_max"] = max(r[key] for r in active)
        result[key+"_end"] = end[key]
    for label, key in [("Total frames rendered","frames"),("Janky frames","janky"),("95th percentile","frame_p95_ms")]:
        readings = re.findall(rf"^{label}:\s*(\d+)", adb, re.M)
        result[key] = int(readings[-1]) if readings else ""
    return result


if __name__ == "__main__":
    rows = [summarize(Path(name)) for name in sys.argv[1:]]
    writer = csv.DictWriter(sys.stdout, fieldnames=rows[0].keys(),lineterminator="\n")
    writer.writeheader()
    writer.writerows(rows)
