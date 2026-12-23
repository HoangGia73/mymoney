"""So sánh mẫu thô độc lập, không dùng p50_ms (phần tử giữa phía trên)."""
import csv
import json
import math
import statistics as st
from pathlib import Path

BEFORE = Path("benchmarks/results/phase38-20261208")
AFTER = Path("benchmarks/results/phase382-20261215")
TARGET = {"dashboard_snapshot": 300, "history_latest_250": 200, "history_search": 300,
          "create_income": 150, "create_expense": 150, "edit_transaction": 200,
          "delete_transaction": 200, "transfer": 200, "monthly_statistics": 300,
          "yearly_statistics": 500}


def load(root, name):
    return json.loads((root / name).read_text(encoding="utf-8-sig"))


def metrics(root, size, legs):
    raw = load(root, f"phase38-results-{size}.json")
    assert raw["seed"] == 381 and raw["completed"] and raw["warmups"] == 3
    assert raw["query_callback"] and raw["build"] == "debug"
    for state in ("before", "after"):
        assert raw[state]["logical_transactions"] == size
        assert raw[state]["physical_ledger_rows"] == legs
    result = {m["operation"]: m for m in raw["metrics"]}
    assert len(result) == 20
    detail = load(root, f"phase38-account-detail-{size}.json")
    assert detail["warmups"] == 3 and not detail["query_callback"]
    result["account_detail_read_model"] = detail
    return result


def describe(m):
    samples = m["samples_ms"]
    assert len(samples) == 30 and all(x > 0 for x in samples)
    result = dict(min=min(samples), median=st.median(samples),
                  p95=sorted(samples)[math.ceil(.95 * len(samples)) - 1], max=max(samples))
    for key in ("query_counts", "cpu_ms", "gc_counts", "history_rows"):
        if key in m:
            result[key] = st.median(m[key]) if isinstance(m[key], list) else m[key]
    return result


def write(name, rows):
    with (AFTER / name).open("w", newline="", encoding="utf8") as f:
        writer = csv.DictWriter(f, list(dict.fromkeys(k for r in rows for k in r)))
        writer.writeheader()
        writer.writerows(rows)


rows = []
for size, legs in [(0, 0), (1000, 1399), (10000, 13999), (50000, 69999), (100000, 139999)]:
    old, new = [metrics(root, size, legs) for root in (BEFORE, AFTER)]
    assert old.keys() == new.keys()
    assert old["account_detail_read_model"]["history_rows"] == new["account_detail_read_model"]["total_rows"]
    for op in old:
        before, after = describe(old[op]), describe(new[op])
        row = dict(dataset=size, operation=op, n=30, warmups=3)
        for label, values in (("old", before), ("new", after)):
            row.update({label + "_" + key: value for key, value in values.items()})
        for k in ("min", "median", "p95", "max"):
            row[k + "_saved_ms"] = before[k] - after[k]
            row[k + "_saved_pct"] = row[k + "_saved_ms"] * 100 / before[k]
        target = TARGET.get(op) if size == 50000 else None
        row["target_ms"] = target
        row["status"] = ("PASS" if after["p95"] <= target else "FAIL") if target else ""
        rows.append(row)
write("comparison.csv", rows)
write("regressions.csv", [row for row in rows if row["p95_saved_pct"] < -10])
print(len(rows), "cells,", sum(r["p95_saved_pct"] < -10 for r in rows), "P95 regressions > 10%")
