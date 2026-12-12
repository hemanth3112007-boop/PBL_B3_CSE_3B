#!/usr/bin/env python3
"""
SkillLoop AI — Reproducible Concurrent Load & Throughput Benchmark
Usage: python reports/measure_load.py [base_url]
Default base_url: http://localhost:8080
Outputs: reports/load_measurements.json
"""
import concurrent.futures
import json
import os
import statistics
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

BASE_URL = (sys.argv[1] if len(sys.argv) > 1 else os.environ.get("SKILLLOOP_BASE_URL", "http://localhost:8080")).rstrip("/")
OUT_PATH = Path(__file__).resolve().parent / "load_measurements.json"


def http_get(path: str, token: str | None = None) -> tuple[int, float]:
    url = f"{BASE_URL}{path}"
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, headers=headers, method="GET")
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            resp.read()
            return resp.status, (time.perf_counter() - t0) * 1000.0
    except urllib.error.HTTPError as e:
        e.read()
        return e.code, (time.perf_counter() - t0) * 1000.0
    except Exception:
        return 0, (time.perf_counter() - t0) * 1000.0


def login(username: str, password: str) -> str:
    req = urllib.request.Request(
        f"{BASE_URL}/api/auth/login",
        data=json.dumps({"usernameOrEmail": username, "password": password}).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        body = json.loads(resp.read().decode("utf-8"))
        return body["data"]["token"]


def percentile(sorted_vals: list[float], pct: float) -> float:
    if not sorted_vals:
        return 0.0
    idx = min(len(sorted_vals) - 1, max(0, int(round((pct / 100.0) * (len(sorted_vals) - 1)))))
    return round(sorted_vals[idx], 2)


def run_scenario(name: str, workers: int, requests_per_worker: int, targets: list[tuple[str, str | None]]):
    latencies = []
    status_counts: dict[str, int] = {}

    def worker_fn(worker_idx: int):
        local = []
        for i in range(requests_per_worker):
            path, tok = targets[(worker_idx + i) % len(targets)]
            local.append(http_get(path, tok))
        return local

    t_start = time.perf_counter()
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [pool.submit(worker_fn, w) for w in range(workers)]
        for f in concurrent.futures.as_completed(futures):
            for status, ms in f.result():
                latencies.append(ms)
                key = str(status)
                status_counts[key] = status_counts.get(key, 0) + 1
    total_sec = time.perf_counter() - t_start

    total_reqs = len(latencies)
    ok_reqs = status_counts.get("200", 0)
    latencies.sort()
    result = {
        "scenario": name,
        "concurrentClients": workers,
        "totalRequests": total_reqs,
        "http200Count": ok_reqs,
        "errorCount": total_reqs - ok_reqs,
        "statusBreakdown": status_counts,
        "elapsedSeconds": round(total_sec, 3),
        "throughputReqPerSec": round(total_reqs / total_sec, 2) if total_sec > 0 else 0.0,
        "latencyMs": {
            "min": round(latencies[0], 2) if latencies else 0.0,
            "mean": round(statistics.mean(latencies), 2) if latencies else 0.0,
            "p50": percentile(latencies, 50),
            "p95": percentile(latencies, 95),
            "p99": percentile(latencies, 99),
            "max": round(latencies[-1], 2) if latencies else 0.0,
        },
    }
    print(
        f"[{name}] {workers} clients x {requests_per_worker} reqs = {total_reqs} total | "
        f"{ok_reqs} OK | {result['throughputReqPerSec']} req/s | "
        f"p50={result['latencyMs']['p50']} ms | p95={result['latencyMs']['p95']} ms | p99={result['latencyMs']['p99']} ms"
    )
    return result


def main():
    print(f"Running SkillLoop AI load benchmark against {BASE_URL} ...\n")
    admin_token = login("admin", "admin123")
    employer_token = login("tcs_recruiter", "employer123")
    trainee_token = login("dhanush", "trainee123")

    # Warm-up pass
    for path, tok in [("/actuator/health", None), ("/api/analytics/overview", admin_token), ("/api/claims/me", trainee_token)]:
        http_get(path, tok)

    mixed_targets = [
        ("/actuator/health", None),
        ("/api/courses", admin_token),
        ("/api/analytics/overview", admin_token),
        ("/api/analytics/company-staffing", employer_token),
        ("/api/staffing/projects", employer_token),
        ("/api/claims/me", trainee_token),
    ]

    scenarios = [
        run_scenario("Steady 10-Client Mixed API Load (330 tx)", workers=10, requests_per_worker=33, targets=mixed_targets),
        run_scenario("Burst 50-Client Concurrent API Load (250 tx)", workers=50, requests_per_worker=5, targets=mixed_targets),
    ]

    output = {
        "generatedAtUtc": datetime.now(timezone.utc).isoformat(),
        "baseUrl": BASE_URL,
        "scenarios": scenarios,
    }
    OUT_PATH.write_text(json.dumps(output, indent=2), encoding="utf-8")
    print(f"\nSaved load benchmark results -> {OUT_PATH}")


if __name__ == "__main__":
    main()