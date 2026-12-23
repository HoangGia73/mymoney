"""Kiểm tra độc lập trên mẫu thô, ghép từng ô với đối chứng cùng phiên nếu có."""
import csv
import json
import random
import statistics as st
from collections import Counter
from pathlib import Path

ROOT = Path("benchmarks/results")
OUT = ROOT / "phase383-20261215"
OLD = ROOT / "phase38-20261208"
NEW = ROOT / "phase382-20261215"
OUT.mkdir(exist_ok=True, parents=True)
controls = []
for name in ["phase382-control.json", "phase382-delete.json"]:
    controls.extend(json.loads((NEW / name).read_bytes()))


def metric(folder, n, op):
    if op == "account_detail_read_model":
        return json.loads((folder / f"phase38-account-detail-{n}.json").read_bytes())
    doc = json.loads((folder / f"phase38-results-{n}.json").read_bytes())
    assert doc["completed"] and doc["seed"] == 381 and doc["warmups"] == 3
    return next(x for x in doc["metrics"] if x["operation"] == op)


def p95(t):
    assert len(t) == 30
    return sorted(t)[28]


def explain(op):
    if op.startswith("history") or op == "transaction_detail":
        return "JOIN mới và sort theo nhóm timestamp. Không có A/B SQL riêng cho bộ này."
    if op in ("account_balance", "all_account_balances", "net_worth", "archive_account", "update_opening"):
        return "Đường đọc số dư và guard toàn sổ không đổi. Chưa tách được contention, cache hoặc lịch coroutine."
    if op == "account_detail_read_model":
        return "Đổi sang một transaction, thêm truy vấn tổng kỳ và kiểm tra khóa khi trang trống."
    if op.endswith("statistics"):
        return "Projection kỳ mới, guard toàn sổ giữ nguyên. Chưa tách chi phí validation khỏi đọc kỳ."
    if op == "edit_transaction":
        return "Đổi projection tổng kỳ và replay. Không có đối chứng edit cùng phiên."
    if op in ("dashboard_snapshot","reopen_first_overview_os_cache_warm"):
        return "Truy vấn DISTINCT, kỳ và top 5 thay cho đọc header. Khi rỗng vẫn chịu chi phí thiết lập."
    return "Vẫn đọc đủ ledger, kiểm tra storage và tiền tố. Không có collector UI trong phép đo."


rng = random.Random(383)
rows = []
for item in csv.DictReader((NEW / "comparison.csv").open(encoding="utf8")):
    n, op = int(item["dataset"]), item["operation"]
    a, b = [metric(folder, n, op) for folder in (OLD, NEW)]
    old, new = p95(a["samples_ms"]), p95(b["samples_ms"])
    if new <= old * 1.10:
        continue
    row = dict(size=n, operation=op, old_p95=old, new_p95=new, increase_pct=100*(new/old-1))
    for key, data in (("before", a), ("after", b)):
        for k in ("cpu_ms","query_counts","gc_counts","samples_ms"):
            row[key+"_"+k] = st.median(data[k]) if k in data else ""
        if "gc_counts" in data:
            slow = sorted(zip(data["samples_ms"],data["gc_counts"],data["cpu_ms"]))[-2:]
            row[key+"_tail_gc"] = [x[1] for x in slow]
            row[key+"_tail_cpu"] = [x[2] for x in slow]
    reason = explain(op)
    status = "INCONCLUSIVE"
    pair = [x for x in controls if x["size"]==n and x["operation"]==op and x["iteration"]>=3]
    if pair:
        s, t = [[x["ms"] for x in sorted(pair,key=lambda r:r["iteration"]) if x["legacy"]==flag] for flag in (True,False)]
        assert len(s)==len(t)==30
        ratios = []
        for _ in range(2000):
            idx = rng.choices(range(30), k=30)
            ratios.append(p95([t[i] for i in idx])/p95([s[i] for i in idx]))
        ratios.sort()
        row.update(control_old=p95(s),control_new=p95(t),ratio_low=ratios[49],ratio_high=ratios[1949],
                   paired_median_delta=st.median(y-x for x,y in zip(s,t)))
        if ratios[1949] < 1.10 and p95(t) < new/1.10 and new/old > ratios[1949]:
            status = "BENCHMARK VARIABILITY"
            reason += " Mức tăng gốc vượt dải bootstrap ghép cặp, P95 mới đổi >10% giữa phiên, cận trên đối chứng dưới 1,10."
        elif ratios[49] > 1.10:
            status = "CONFIRMED REGRESSION"
            reason += " Cận dưới tỷ số P95 đối chứng vượt 1,10."
        else:
            reason += " Đối chứng không đủ tách mức tăng khỏi biến thiên đuôi."
    trial = [x for x in json.loads((OUT/"phase383-control.json").read_bytes())
             if x["size"]==n and x["operation"]==op and x["iteration"]>=3]
    if trial:
        for oldflag, label in ((True,"legacy"),(False,"current")):
            values=[x for x in trial if x["legacy"]==oldflag]
            t=sorted(x["ms"] for x in values)
            assert len(t)==30
            for name,val in dict(min=t[0],median=st.median(t),p95=t[28],max=t[-1],
                                 cpu=st.median(x["cpu_ms"] for x in values),sql=st.median(x["queries"] for x in values)).items():
                row["repeat_"+label+"_"+name]=val
        repeat_ratio=row["repeat_current_p95"]/row["repeat_legacy_p95"]
        reason += f" Tỷ số P95 AB/BA lần hai {repeat_ratio:.3f}."
        if repeat_ratio>1.10 or (status=="CONFIRMED REGRESSION" and repeat_ratio<=1.10):
            status="INCONCLUSIVE"
    row.update(status=status,reason=reason)
    rows.append(row)
assert len(rows)==64
with (OUT/"investigation.csv").open("w",newline="",encoding="utf8") as f:
    w=csv.DictWriter(f,list(dict.fromkeys(k for row in rows for k in row)))
    w.writeheader()
    w.writerows(rows)
print(Counter(x["status"] for x in rows))
for x in rows:
    if "control_new" in x:
        print(x["size"],x["operation"],round(x["ratio_low"],2),round(x["ratio_high"],2),x["status"])
