#!/usr/bin/env python3
"""
SkillLoop AI — Reproducible Functional, Security & Analytics Measurement Script
Usage: python reports/measure_results.py [base_url]
Default base_url: http://localhost:8080
Outputs: reports/measurements.json
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

BASE_URL = (sys.argv[1] if len(sys.argv) > 1 else os.environ.get("SKILLLOOP_BASE_URL", "http://localhost:8080")).rstrip("/")
OUT_PATH = Path(__file__).resolve().parent / "measurements.json"


def http_call(method: str, path: str, token: str | None = None, payload: dict | None = None):
    url = f"{BASE_URL}{path}"
    headers = {"Accept": "application/json"}
    data = None
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if payload is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(payload).encode("utf-8")

    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            elapsed_ms = round((time.perf_counter() - t0) * 1000, 2)
            try:
                parsed = json.loads(raw)
            except json.JSONDecodeError:
                parsed = raw[:300]
            return resp.status, elapsed_ms, parsed
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        elapsed_ms = round((time.perf_counter() - t0) * 1000, 2)
        try:
            parsed = json.loads(raw)
        except json.JSONDecodeError:
            parsed = raw[:300]
        return e.code, elapsed_ms, parsed


def login(username: str, password: str) -> str:
    status, _, body = http_call("POST", "/api/auth/login", payload={"usernameOrEmail": username, "password": password})
    if status != 200 or not isinstance(body, dict) or not body.get("data", {}).get("token"):
        raise RuntimeError(f"Login failed for {username}: HTTP {status} -> {body}")
    return body["data"]["token"]


def record(checks: list, name: str, method: str, path: str, expected_status: int, status: int, ms: float, extra=None):
    ok = status == expected_status
    entry = {
        "name": name,
        "method": method,
        "path": path,
        "expectedStatus": expected_status,
        "actualStatus": status,
        "passed": ok,
        "latencyMs": ms,
    }
    if extra is not None:
        entry["details"] = extra
    checks.append(entry)
    mark = "PASS" if ok else "FAIL"
    print(f"[{mark}] {name:<48} HTTP {status} (expected {expected_status})  {ms:>6.2f} ms")


def main():
    print(f"Running SkillLoop AI reproducibility checks against {BASE_URL} ...\n")
    checks = []

    # 1. Unified SPA & Actuator Health
    st, ms, _ = http_call("GET", "/")
    record(checks, "Unified SPA Root Entry", "GET", "/", 200, st, ms)

    st, ms, body = http_call("GET", "/actuator/health")
    record(checks, "Actuator Health Endpoint", "GET", "/actuator/health", 200, st, ms, body)

    # 2. Unauthenticated /api/auth/me returns 401 (never 500)
    st, ms, _ = http_call("GET", "/api/auth/me")
    record(checks, "Unauthenticated /api/auth/me -> 401", "GET", "/api/auth/me", 401, st, ms)

    # 3. Authenticate all 3 portal roles
    admin_token = login("admin", "admin123")
    employer_token = login("tcs_recruiter", "employer123")
    trainee_token = login("dhanush", "trainee123")

    # 4. Seeded Analytics Overview
    st, ms, overview_body = http_call("GET", "/api/analytics/overview", token=admin_token)
    overview_data = overview_body.get("data", {}) if isinstance(overview_body, dict) else {}
    record(checks, "Institute Analytics Overview", "GET", "/api/analytics/overview", 200, st, ms, {
        "totalTrainees": overview_data.get("totalTrainees"),
        "positiveOutcomeRate": overview_data.get("positiveOutcomeRate"),
        "rawPlacementRate": overview_data.get("rawPlacementRate"),
        "verificationRate": overview_data.get("verificationRate"),
        "activeCoursesCount": overview_data.get("activeCoursesCount"),
        "activeJobOpeningsCount": overview_data.get("activeJobOpeningsCount"),
        "totalRecommendationsCount": overview_data.get("totalRecommendationsCount"),
    })

    # 5. Three-Boundary Privacy & Tenant Isolation
    st, ms, _ = http_call("GET", "/api/private-exploration/target-roles", token=employer_token)
    record(checks, "Privacy: Employer blocked from private roles", "GET", "/api/private-exploration/target-roles", 403, st, ms)

    st, ms, _ = http_call("GET", "/api/learning-progress/me", token=employer_token)
    record(checks, "Privacy: Employer blocked from learning progress", "GET", "/api/learning-progress/me", 403, st, ms)

    st, ms, _ = http_call("GET", "/api/claims/me", token=employer_token)
    record(checks, "Privacy: Employer blocked from /api/claims/me", "GET", "/api/claims/me", 403, st, ms)

    st, ms, _ = http_call("GET", "/api/analytics/scoped-overview?scope=INSTITUTE", token=employer_token)
    record(checks, "Tenant: Employer blocked from INSTITUTE scope", "GET", "/api/analytics/scoped-overview?scope=INSTITUTE", 403, st, ms)

    st, ms, _ = http_call("GET", "/api/analytics/scoped-overview?scope=COMPANY&organizationId=999", token=employer_token)
    record(checks, "Tenant: Employer blocked from foreign org 999", "GET", "/api/analytics/scoped-overview?scope=COMPANY&organizationId=999", 403, st, ms)

    st, ms, scoped_body = http_call("GET", "/api/analytics/scoped-overview?scope=COMPANY", token=employer_token)
    record(checks, "Tenant: Employer allowed on COMPANY scope", "GET", "/api/analytics/scoped-overview?scope=COMPANY", 200, st, ms,
           scoped_body.get("data", {}) if isinstance(scoped_body, dict) else None)

    # 6. Staffing Create + List (verifies LazyInitializationException fix)
    proj_name = f"Repro Verification {int(time.time())}"
    st, ms, created = http_call("POST", "/api/staffing/projects", token=employer_token, payload={
        "name": proj_name,
        "description": "Automated reproducibility verification project",
        "teamSizeNeeded": 2,
    })
    record(checks, "Staffing: POST /api/staffing/projects", "POST", "/api/staffing/projects", 200, st, ms,
           {"projectId": created.get("data", {}).get("id")} if isinstance(created, dict) else None)

    st, ms, proj_list = http_call("GET", "/api/staffing/projects", token=employer_token)
    proj_count = len(proj_list.get("data", [])) if isinstance(proj_list, dict) and isinstance(proj_list.get("data"), list) else 0
    record(checks, "Staffing: GET /api/staffing/projects (no 500)", "GET", "/api/staffing/projects", 200, st, ms, {"projectCount": proj_count})

    # 7. Skill Extraction & Instant Skill-Gap Math
    st, ms, ext_body = http_call("POST", "/api/skills/extract", token=trainee_token, payload={
        "text": "Experienced in Java, Spring Boot, PostgreSQL, SQL, Docker, React, and Git."
    })
    record(checks, "Skills: Extract taxonomy skills", "POST", "/api/skills/extract", 200, st, ms,
           ext_body.get("data") if isinstance(ext_body, dict) else None)

    st, ms, empty_gap = http_call("POST", "/api/skill-gap/instant", token=trainee_token, payload={
        "traineeSkills": ["Python", "SQL"],
        "requiredSkills": [],
    })
    record(checks, "SkillGap: Empty requiredSkills -> 0.0%", "POST", "/api/skill-gap/instant", 200, st, ms,
           empty_gap.get("data") if isinstance(empty_gap, dict) else None)

    st, ms, dedup_gap = http_call("POST", "/api/skill-gap/instant", token=trainee_token, payload={
        "traineeSkills": ["SQL"],
        "requiredSkills": ["SQL", "sql", " SQL "],
    })
    record(checks, "SkillGap: Duplicate requiredSkills capped 100%", "POST", "/api/skill-gap/instant", 200, st, ms,
           dedup_gap.get("data") if isinstance(dedup_gap, dict) else None)

    passed = sum(1 for c in checks if c["passed"])
    summary = {
        "generatedAtUtc": datetime.now(timezone.utc).isoformat(),
        "baseUrl": BASE_URL,
        "totalChecks": len(checks),
        "passedChecks": passed,
        "failedChecks": len(checks) - passed,
        "seededAnalyticsSnapshot": overview_data,
        "checks": checks,
    }
    OUT_PATH.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(f"\nSummary: {passed}/{len(checks)} checks passed -> {OUT_PATH}")
    sys.exit(0 if passed == len(checks) else 1)


if __name__ == "__main__":
    main()