"""Đối chứng chẩn đoán 50k và 100k. Không thay mẫu của phiên chính."""
import csv
import hashlib
import json
import subprocess
from pathlib import Path
from statistics import median
from phase383_lab import ADB, OUT, journey

for size, order, count, output in [
    (50000, ["after","before","before","after"], 15, "ui-control.csv"),
    (100000, ["before","after","after","before","before","after"], 10, "ui-control-100000.csv"),
]:
    groups = {}
    for i, label in enumerate(order):
        name = f"diagnostic-{i}-{label}"
        lab = Path("build/phase383-" + label)
        assert 'android:name="android.app.Application"' in (lab/"app/src/main/AndroidManifest.xml").read_text(encoding="utf8")
        path = OUT / f"{name}-{size}.json"
        if not path.exists():
            for suffix in ("debug/app-debug.apk","androidTest/debug/app-debug-androidTest.apk"):
                apk = lab/"app/build/outputs/apk"/suffix
                print(name, suffix, hashlib.sha256(apk.read_bytes()).hexdigest(), flush=True)
                subprocess.run([ADB,"install","-r",str(apk)],check=True)
            journey(name,size,count+3)
        doc = json.loads(path.read_bytes())
        assert doc["size"]==size and doc["rounds"]==count+3
        for s in doc["samples"]:
            if s["iteration"]>=3:
                groups.setdefault(s["op"],{}).setdefault(label,[]).append(s["ms"])
    rows = []
    for op, pair in groups.items():
        row = dict(operation=op)
        for label, values in pair.items():
            assert len(values)==30
            row.update({label+"_"+k:v for k,v in dict(min=min(values),median=median(values),
                p95=sorted(values)[28],max=max(values),**{f"block{i//count}":median(values[i:i+count]) for i in range(0,30,count)}).items()})
        row["increase_pct"] = 100*(row["after_p95"]/row["before_p95"]-1)
        rows.append(row)
    with (OUT/output).open("w",encoding="utf8",newline="") as f:
        writer=csv.DictWriter(f,rows[0].keys())
        writer.writeheader()
        writer.writerows(rows)
