"""汇总 JMeter JTL（CSV）结果，输出每个 label 的请求数、错误数、吞吐量及延迟分位数。"""
import csv
import sys
from collections import defaultdict


def percentile(values, p):
    if not values:
        return 0
    values.sort()
    index = min(len(values) - 1, int(len(values) * p))
    return values[index]


def summarize(path):
    stats = defaultdict(lambda: {"count": 0, "errors": 0, "elapsed": 0, "values": [], "start": None, "end": None})
    with open(path, newline="", encoding="utf-8", errors="ignore") as handle:
        reader = csv.DictReader(handle)
        for row in reader:
            label = row.get("label", "")
            item = stats[label]
            item["count"] += 1
            if row.get("success") != "true":
                item["errors"] += 1
            elapsed = int(float(row.get("elapsed", 0) or 0))
            item["elapsed"] += elapsed
            item["values"].append(elapsed)
            ts = int(float(row.get("timeStamp", 0) or 0))
            item["start"] = ts if item["start"] is None else min(item["start"], ts)
            item["end"] = ts + elapsed if item["end"] is None else max(item["end"], ts + elapsed)

    print(f"=== {path} ===")
    print(f"{'label':<28}{'count':>10}{'errors':>8}{'ops/s':>10}{'avg(ms)':>9}{'p95(ms)':>9}{'p99(ms)':>9}{'max(ms)':>9}")
    total_count = total_errors = 0
    for label, item in sorted(stats.items()):
        duration = max(1, (item["end"] - item["start"])) / 1000.0
        print(f"{label:<28}{item['count']:>10}{item['errors']:>8}{item['count'] / duration:>10.0f}"
              f"{item['elapsed'] / item['count']:>9.2f}{percentile(item['values'], 0.95):>9}"
              f"{percentile(item['values'], 0.99):>9}{max(item['values']):>9}")
        total_count += item["count"]
        total_errors += item["errors"]
    print(f"TOTAL count={total_count} errors={total_errors} error_rate={total_errors / max(1, total_count) * 100:.4f}%")
    print()


if __name__ == "__main__":
    for jtl in sys.argv[1:]:
        summarize(jtl)
