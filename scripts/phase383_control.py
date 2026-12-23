"""Đối chứng độc lập theo cặp, giữ nguyên hai ranh giới ghi của 3.8.2."""
from pathlib import Path
import phase382_benchmark as bench

bench.OUT = Path("benchmarks/results/phase383-20261215")
source = Path("scripts/phase382_control.py").read_text(encoding="utf8")
source = source.replace("listOf(0,1000,10000,50000,100000)", "listOf(0,1000,10000,50000)")
source = source.replace('listOf("dashboard_snapshot","create_income","create_expense","transfer")', 'listOf("create_income","transfer")')
source = source.replace("phase382-control.json", "phase383-control.json")
exec(compile(source, "phase382_control.py", "exec"))
