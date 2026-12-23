"""Thống kê từ mẫu thô. Tách hai lớp số liệu chẩn đoán UI và startup."""
import csv
import json
import math
from statistics import median
from phase383_lab import OUT, SIZES


def describe(values):
    return dict(n=len(values), minimum=min(values), median=median(values),
                p95=sorted(values)[math.ceil(.95*len(values))-1] if len(values)>=30 else None, maximum=max(values))


def write(name, rows):
    if not rows:
        return
    with (OUT/name).open("w",newline="",encoding="utf8") as f:
        writer = csv.DictWriter(f,list(dict.fromkeys(key for row in rows for key in row)))
        writer.writeheader()
        writer.writerows(rows)


def data(label, size):
    paths = [OUT/f"block{i}-{label}-100000.json" for i in range(3)] if size==100000 else [OUT/f"{label}-{size}.json"]
    if not all(p.exists() for p in paths):
        return None
    samples,frames,home=[],[],[]
    for path in paths:
        doc=json.loads(path.read_bytes())
        assert doc["size"]==size and doc["rounds"]==(13 if size==100000 else 33)
        batch=[x for x in doc["samples"] if x["iteration"]>=3]
        samples.extend(batch)
        frames.extend(f for f in doc["frames"] if f[5]>=batch[0]["begin_ns"] and f[0]>0 and f[1]>0)
        home.append(doc["homeMs"])
    return dict(samples=samples,frames=frames,homeMs=median(home))


journeys=[]
frames=[]
startup=[]
composition=[]
per_action=[]
for size in SIZES:
    for label in ["before","after"]:
        doc=data(label,size)
        if not doc:
            continue
        samples=[x for x in doc["samples"] if x["iteration"]>=3]
        series=[f for f in doc["frames"] if f[5]>=samples[0]["begin_ns"] and f[0]>0 and f[1]>0]
        durations=[f[0]/1e6 for f in series]
        frames.append(dict(size=size,build=label,**describe(durations),
            missed=sum(f[0]>f[1] for f in series),missed_pct=100*sum(f[0]>f[1] for f in series)/len(series),
            callback_lost=sum(f[4] for f in series),layout_p95=describe([f[2]/1e6 for f in series])["p95"],
            draw_p95=describe([f[3]/1e6 for f in series])["p95"],initial_home_ms=doc["homeMs"]))
        for op in dict.fromkeys(x["op"] for x in samples):
            group=[x for x in samples if x["op"]==op]
            assert len(group)==30
            result=dict(size=size,build=label,operation=op,**describe([x["ms"] for x in group]))
            result.update(allocated_median=median(x["allocated"] for x in group),gc_events=sum(x["gc"] for x in group))
            for name in ("sql","historySql","timelineSql","AccountRow","TransactionRow","MainNavigation"):
                result[name]=median(x["counts"].get(name,0) for x in group)
            journeys.append(result)
            from bisect import bisect_left
            ordered=sorted(series,key=lambda f:f[5])
            times=[f[5] for f in ordered]
            observed=[]
            for x in group:
                start=x["begin_ns"]
                observed.extend(ordered[bisect_left(times,start):bisect_left(times,start+round(x["ms"]*1e6))])
            if observed:
                per_action.append(dict(size=size,build=label,operation=op,**describe([f[0]/1e6 for f in observed]),
                    missed=sum(f[0]>f[1] for f in observed),deadline_median=median(f[1]/1e6 for f in observed),
                    layout_median=median(f[2]/1e6 for f in observed),draw_median=median(f[3]/1e6 for f in observed)))
            for name in sorted(set(k for x in group for k in x["counts"]) - {"sql","historySql","timelineSql"}):
                v=[x["counts"].get(name,0) for x in group]
                if sum(v):
                    composition.append(dict(size=size,build=label,operation=op,scope=name,**describe(v),total=sum(v)))
    path=OUT/f"startup-{size}.json"
    if path.exists():
        raw=json.loads(path.read_bytes())
        for mode in ["COLD","WARM"]:
            retry=OUT/f"startup-warm-retry-{size}.json"
            source=json.loads(retry.read_bytes()) if mode=="WARM" and retry.exists() else raw
            s=[x for x in source if x["mode"]==mode and not x["warmup"]]
            assert all("LaunchState: "+mode in x["am_output"] and "frames" in x for x in s)
            assert len(s)==(30 if size==50000 else 3)
            for k in ["TotalTime_ms","activity_create_to_data_frame_ms"]:
                startup.append(dict(size=size,mode=mode,metric=k,**describe([x[k] for x in s])))
write("journeys.csv",journeys)
write("frames.csv",frames)
write("action-frames.csv",per_action)
write("startup.csv",startup)
write("composition.csv",composition)
paired=[]
for b in journeys:
    if b["build"]!="after":
        continue
    a=next(x for x in journeys if x["size"]==b["size"] and x["build"]=="before" and x["operation"]==b["operation"])
    row=dict(size=a["size"],operation=a["operation"])
    for key in ("median","p95","minimum","maximum","allocated_median","gc_events","historySql","sql","timelineSql","AccountRow","TransactionRow"):
        row["before_"+key]=a[key]
        row["after_"+key]=b[key]
    row["saved_ms"]=a["p95"]-b["p95"]
    row["saved_pct"]=row["saved_ms"]*100/a["p95"]
    paired.append(row)
write("ui-comparison.csv",paired)
write("ui-flags.csv",[r for r in paired if r["saved_pct"] < -10])
print(len(journeys),"series",len(paired),"pairs",sum(r["saved_pct"] < -10 for r in paired),"flags")

# Phân tích hai mẫu chậm nhất, không loại ngoại lệ.
diagnostics=[]
for r in paired:
    if r["saved_pct"]>=-10:
        continue
    row=dict(size=r["size"],operation=r["operation"],increase_ms=-r["saved_ms"],increase_pct=-r["saved_pct"])
    for label in ("before","after"):
        samples=[s for s in data(label,r["size"])["samples"] if s["op"]==r["operation"]]
        tail=sorted(samples,key=lambda x:x["ms"])[-2:]
        row[label+"_median"]=median(s["ms"] for s in samples)
        for field in ("ms","allocated","gc","sql","historySql","timelineSql","MainNavigation","TransactionRow","AccountRow"):
            row[label+"_tail_"+field]="/".join(str(s.get(field,s["counts"].get(field,0))) for s in tail)
        for i in range(3):
            row[f"{label}_median_{i}"]=median(s["ms"] for s in samples[i*10:i*10+10])
    row["status"]="INCONCLUSIVE"
    diagnostics.append(row)
write("ui-diagnostics.csv",diagnostics)

targets=dict(dashboard_snapshot=300,monthly_statistics=300,yearly_statistics=500,history_latest_250=200,
             history_search=300,create_income=150,create_expense=150,transfer=200,edit_transaction=200,delete_transaction=200)
backend="phase38-results-50000.json"
if (OUT/backend).exists():
    def metrics(folder):
        doc=json.loads((folder/backend).read_bytes())
        assert doc["completed"] and doc["dataset"]==50000 and doc["warmups"]==3 and doc["samples"]==30
        return {m["operation"]:m for m in doc["metrics"]}
    old,new=metrics(OUT.parent/"phase382-20261215"),metrics(OUT)
    assert old.keys()==new.keys() and len(new)==20
    rows=[]
    for op in old:
        row=dict(operation=op)
        for label,series in [("before",old),("after",new)]:
            m=series[op]
            assert len(m["samples_ms"])==30
            for k,v in describe(m["samples_ms"]).items():
                row[label+"_"+k]=v
            row[label+"_cpu"]=median(m["cpu_ms"])
            row[label+"_sql"]=median(m["query_counts"])
            row[label+"_gc"]=sum(m["gc_counts"])
        row["increase_pct"]=100*(row["after_p95"]/row["before_p95"]-1)
        if op in targets:
            row["target"]=targets[op]
            row["status"]="PASS" if row["after_p95"]<=targets[op] else "FAIL"
        rows.append(row)
    write("backend-comparison.csv",rows)
