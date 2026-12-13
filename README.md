<div align="center">

<img src="docs/assets/banner.svg" alt="SkillLoopAI: verified skills, private growth, closed loop" width="100%"/>

<br/>

<img src="https://skillicons.dev/icons?i=java,spring,react,ts,vite,tailwind,threejs,postgres,docker,maven,py,nodejs,git,github&perline=14" alt="Technology icons"/>

<br/><br/>

![Tests](https://img.shields.io/badge/JUnit%205-73%2F73%20passing-2ea44f?style=flat-square&logo=junit5&logoColor=white)
![Java](https://img.shields.io/badge/Java-21%20LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?style=flat-square&logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?style=flat-square&logo=typescript&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=flat-square&logo=vite&logoColor=white)
![Tailwind](https://img.shields.io/badge/Tailwind-v4-06B6D4?style=flat-square&logo=tailwindcss&logoColor=white)
![Ollama](https://img.shields.io/badge/Ollama-local%20SLM-000000?style=flat-square&logo=ollama&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-prod-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-ready-2496ED?style=flat-square&logo=docker&logoColor=white)

**Verified capability. Private growth. Audited staffing. One closed loop.**

[Overview](#-what-is-skillloopai) · [Architecture](#-system-architecture) · [Novelties](#-novelties-verified-against-prior-art) · [AI Engine](#-the-local-ai-engine) · [Tests & Benchmarks](#-tests--benchmarks) · [Quick Start](#-quick-start) · [Team](#-team)

</div>

---

## 🔭 What is SkillLoopAI?

SkillLoopAI connects three things that are usually run as separate tools: **an individual's career growth**, **an employer's project staffing**, and **an institution's training quality**. It does this inside one platform with two strictly separated organizational scopes (`INSTITUTE` and `COMPANY`) and three **backend-enforced data boundaries**:

| Boundary | What lives there | Who can read it |
| :-- | :-- | :-- |
| **Private Employee Workspace** | `PRIVATE` skill claims, `TargetRole`s, `PrivateExploration` analyses, `LearningProgress`, Defense-of-Work sessions | Only the employee (resolved from their own JWT). Manager and employer tokens receive `403`. |
| **Employer-Visible Record** | `EMPLOYER_VISIBLE` claims the employee explicitly submitted, plus `Evidence`, `VerificationRequest`s and `Certification`s | The employee and authorized employers |
| **Employer Records** | `Project`s, `ProjectRole`s, `StaffingComparison`s, `AssignedTraining`, `Assignment`s, `AuditEvent`s | Managers in that organization |

```mermaid
flowchart LR
    A["1. Resume & claims<br/>(private)"] --> B["2. Defend, submit<br/>& verify"]
    B --> C["3. Employer staffing<br/>comparison"]
    C --> D["4. Assigned training<br/>& evidence"]
    D --> E["5. Manager review<br/>& assignment"]
    E --> F["6. Scoped analytics<br/>& curriculum loop"]
    F -. "feeds back" .-> A
    style A fill:#0e1a30,stroke:#22d3ee,color:#e6edf7
    style B fill:#0e1a30,stroke:#34d399,color:#e6edf7
    style C fill:#0e1a30,stroke:#22d3ee,color:#e6edf7
    style D fill:#0e1a30,stroke:#34d399,color:#e6edf7
    style E fill:#0e1a30,stroke:#22d3ee,color:#e6edf7
    style F fill:#0e1a30,stroke:#34d399,color:#e6edf7
```

### At a glance

| | |
| :-- | :-- |
| 🧪 **Test suite** | **73 / 73** JUnit 5 tests passing across 20 test classes (37.01 s) |
| 🔒 **Concurrency** | **0%** bench over-allocation under 6 contention bursts (PESSIMISTIC_WRITE row locks) |
| 🛡️ **Security probes** | **25 / 25** privacy / IDOR calls blocked, **21 / 21** SSRF payloads blocked, **0** HTTP 500s |
| ⚡ **Throughput** | **127.10 req/s**, 100 / 100 requests OK, 65.60 ms median under 10 concurrent clients |
| 🧠 **Local AI** | Fine-tuned **Qwen3-4B (Q4_K_M, ~2.5 GB)** running on Ollama, with Gemini and heuristic fallbacks |
| 🧱 **Codebase** | 149 Java files (~18.5k lines), 28 REST controllers, ~144 endpoints, 32 JPA entities, 10 Flyway migrations |

---

## 🧊 System Architecture

<div align="center">
<img src="docs/assets/architecture-3d.svg" alt="SkillLoopAI exploded 3D layered architecture" width="100%"/>
</div>

SkillLoopAI ships as a **single unified server**: Vite builds the React SPA, Maven copies it into Spring Boot's `static/` folder, and everything is served from port `8080`.

| Layer | Responsibility | Key technologies |
| :-- | :-- | :-- |
| **1. Presentation** | Three role-scoped portals, 3D skyline landing page, resume checker, JD matcher, gap engine | React 19, TypeScript, Vite 8, Tailwind CSS v4, Three.js, Lucide |
| **2. Security & API edge** | Stateless auth, role checks, org-membership scoping, IDOR and SSRF guards, audit logging | Spring Security, jjwt `0.12.6`, Jakarta Validation, Springdoc OpenAPI |
| **3. Domain services** | Claims, Defense Gate, Private Exploration, Staffing, Bench Ledger, Live ATS, Training, Outcomes, Analytics | Spring Boot `3.4.2`, Java 21, Spring Data JPA, Hibernate, Apache PDFBox `3.0.3` |
| **4. AI intelligence** | Skill extraction, JD parsing, live-listing ranking, evidence-grounded gap diagnosis | Ollama (`skillloop` SLM), Gemini REST, deterministic Java heuristics |
| **5. Persistence** | Zero-setup local dev, production-grade DB, versioned schema | H2 (file mode), PostgreSQL, Flyway `V1`–`V10` |

### Backend package map

```text
com.skillloop
├── auth/            JWT login, registration, roles, admin user management
├── config/          Security filter chain, JWT provider, ownership service, OpenAPI, production config guard
├── claims/          SkillClaim, Evidence, VerificationRequest, status history, visibility states
├── defense/         Private Defense-of-Work fault-injection gate
├── exploration/     Private role matching and target-role tracking
├── skills/          AI providers (Ollama, Gemini, heuristic), resume records, live ATS fetcher, skill-gap analysis
├── staffing/        Projects, roles, comparisons, assignments, bench soft-locks, assigned training
├── training/        Courses, batches, enrollments, assessments, certifications, trainees
├── employment/      Outcomes, 3/6/12-month follow-ups, conflict-flagged verification audits
├── recommendations/ Curriculum recommendation workflow (PROPOSED → IMPLEMENTED)
├── analytics/       Scoped INSTITUTE vs COMPANY analytics with small-group suppression
├── audit/           AuditEvent log for profile views, comparisons and decisions
├── org/             Organizations, memberships, employer-visible profile projection
├── seed/            Demo data initializer (disabled under the postgres profile)
└── common/          ApiResponse envelope, global exception handler
```

---

## 🔐 Three Data Boundaries, Enforced Server-Side

<div align="center">
<img src="docs/assets/privacy-boundaries-3d.svg" alt="SkillLoopAI three data boundaries in 3D" width="100%"/>
</div>

Employees decide what employers see. Nothing moves upward unless a human takes an explicit action, and AI can never mark a claim as verified.

```mermaid
stateDiagram-v2
    direction LR
    [*] --> PRIVATE: resume extraction or manual claim
    PRIVATE --> EMPLOYER_VISIBLE: employee explicitly submits to employer
    EMPLOYER_VISIBLE --> WITHDRAWN: employee withdraws
    note right of EMPLOYER_VISIBLE
        Withdrawal is blocked once the claim
        is cited in a completed assignment
    end note
```

Verification status is tracked separately (`UNVERIFIED` → `PENDING` → `DELIVERED` → `EMPLOYER_CONFIRMED` → `INDEPENDENTLY_CORROBORATED`, with `REJECTED`, `DISPUTED`, `EXPIRED` and `APPEALED` branches). Claimant-supplied emails cannot reach `INDEPENDENTLY_CORROBORATED`, and every transition is recorded in `VerificationStatusHistory`.

---

## 🖥️ Three Portals, One App

| Portal | Audience | What you can do |
| :-- | :-- | :-- |
| **Individual** | Employees & trainees | Blank-slate registration, resume upload (`.pdf` `.docx` `.txt` `.md`) with AI extraction, claim review and evidence, **private role exploration**, **Defense-of-Work rehearsal**, employer-assigned training, 3/6/12-month follow-ups in `EN` / `HI` / `KN` |
| **Employer** | Managers & recruiters | Projects and role requirements, **decomposed candidate comparison** (matched, missing, uncertain and the exact readiness formula), assigned training, evidence review, audited assignment decisions, **bench overview with soft-locks** |
| **Institute** | Admins & staff | Courses, batches, enrollments, assessments, certifications, consent-preserving CSV imports, verification queue with conflict flags, scoped analytics with small-group suppression (`< 5` records), curriculum recommendations, public privacy-preserving credential verifier |

---

## 💡 Novelties (Verified Against Prior Art)

Every claim below was checked against academic literature (arXiv, Frontiers, Preprints.org, ResearchGate), open-source repositories and commercial platform documentation (audit date **13 Dec 2026**, commit `7be6a17`). We separate what is genuinely distinctive from what is adapted or shared, so the claims stay honest.

### 🟢 Full novelties: distinctive architectural combinations

#### 1. Private fault-injection Defense-of-Work gate with a non-auto-confirm guardrail
Employees privately stress-test a claimed skill against **three AI-generated fault-injection scenarios** (`FAILURE_MODE`, `CONCURRENCY`, `SECURITY`) before exposing anything to an employer. `DefenseGateService.java` enforces a hard guardrail: **passing an AI defense never auto-verifies a `SkillClaim`**. It only lets the employee promote an inspectable `ASSESSMENT` evidence record for **human manager confirmation**.

```mermaid
sequenceDiagram
    autonumber
    actor E as Employee
    participant G as DefenseGateService
    participant AI as AI evaluator
    actor M as Manager
    E->>G: Start private session for a claim + artifact
    G->>AI: Generate 3 fault-injection questions
    AI-->>G: FAILURE_MODE / CONCURRENCY / SECURITY prompts + expected signals
    E->>G: Submit answers
    G->>AI: Score against expected signals
    alt Garbage answers ("idk")
        G-->>E: Rejected (5 / 5 in tests)
    else Technical defense passes
        G-->>E: Passed. May promote ASSESSMENT evidence
        E->>G: Promote evidence (explicit action)
        Note over G: Claim is NOT auto-verified
        E->>M: Submit to Employer
        M->>M: Human confirmation required
    end
```

> **Prior-art check:** chat-based two-agent LLM oral exams exist in higher education (arXiv:2611.17220) and developer comprehension gaps on AI-assisted code are documented (arXiv:2611.24216). Commercial suites such as Workday Skills Cloud verify skills through internal/external cross-checks, not private fault-injection rehearsal gated behind non-auto-confirm human sign-off.

#### 2. Claim-level privacy firewall and private external role exploration inside a B2B engine
Inside one corporate account, `PrivateExplorationService.java` and `SkillClaim.VisibilityState` let employees keep specific claims `PRIVATE`, rehearse defenses privately, and benchmark themselves against **live external job openings without alerting their employer**. Managers only ever see `EMPLOYER_VISIBLE`, verified capability supply.

> **Prior-art check:** internal talent marketplaces (Fuel50, Workday Talent Marketplace) optimize internal mobility visibility for the employer, and Eightfold Career Hub privacy flags restrict peer-to-peer employee search. Neither gives workers a per-claim privacy firewall for external career benchmarking inside a B2B staffing ledger.

### 🟡 Partial novelties: prior art adapted into tighter engineering

| Novelty | What SkillLoopAI does | Prior art and the real contribution |
| :-- | :-- | :-- |
| **Local 4-task fine-tuned SLM, verbatim-quote filter and honest N/A contract** | One 2.5 GB Q4_K_M Qwen3-4B model (`ml/`) runs four strict JSON tasks. Any skill whose `evidence_quote` is not a **verbatim source substring** is dropped, skill-less JDs return `NO_JD_SKILLS_DETECTED`, and the provider falls back Ollama → Gemini → Java heuristics. | Compact SFT plus deterministic verification for job-skill extraction is published (arXiv:2604.21525; ontology grounding in arXiv:2510.11313). *Contribution:* consolidating all four pipeline stages into one local quantized model with verbatim filtering and explicit abstention. |
| **Per-claim capability half-life decay tied to live bench readiness** | `last_verified_at` decay bands, **`HOT` (≤ 90 days), `COOLING` (≤ 270 days), `DORMANT` (older)**, feed directly into bench staffing so stale skills never inflate readiness (`SkillClaim.java`, `BenchService.java`). | Per-worker skill decay is modeled in adaptive human-AI allocation research (CivicWorkOS, 2026) but is rarely wired into corporate IT bench readiness. |
| **Concurrency-safe bench soft-lock ledger with diagnostic friction buckets** | `PESSIMISTIC_WRITE` row-locked fractional capacity plus verified skill supply and four friction buckets (`ACTIVE_UPSKILLING`, `BLOCKED_BY_SOFT_HOLD`, `ROLLING_OFF_UNMATCHED`, `IDLE_NEEDS_ASSIGNMENT`) that link *why* capacity is blocked to assigned training. | Soft booking and bench views are standard in PSA tools such as Kantata SX. *Contribution:* coupling them with verified claims and friction diagnostics. |
| **Closed-loop institutional training, conflict-flagged audits and curriculum feedback** | Courses, batches, revocable certifications, 3/6/12-month follow-ups and conflict-flagged employer verification audits feed corporate demand into curriculum recommendations. | Market-to-curriculum alignment is well studied (Align My Curriculum, 2019; arXiv:2604.06342). *Contribution:* bridging conflict-flagged audits and live bench demand in one codebase. |

### 🔵 Shared capabilities: solid foundation, not unique inventions

| Capability | Where it lives | Established prior art |
| :-- | :-- | :-- |
| Keyless multi-ATS live job fetching (Greenhouse, Lever, Ashby, Workday, Workable) | `LiveJobListingService` | Open-source aggregators (`job-board-aggregator`, `freehire`). *Our twist:* zero-index on-demand lookup with board-name verification and whole-term abbreviation ranking. |
| Resume parsing and JD skill-gap matching | `ResumeChecker`, `JdMatcher` | Jobscan, Teal, ResumeWorded, Eightfold AI |
| Internal talent marketplace and role matching | `StaffingService` | Fuel50, Gloat, Eightfold Talent Flex, Workday Talent Marketplace |
| Org-wide skill supply vs demand analytics | `AnalyticsService` | Workday Skills Cloud, Lightcast, SkyHive, LinkedIn Talent Insights |
| Courses, batches, assessments, certifications | `training/` | Coursera for Business, Degreed, Cornerstone, Udemy Business, Moodle |
| CSV / webhook sync, alerts, RBAC and JWT security | `BenchIntegrationService`, `config/` | Standard enterprise B2B SaaS baseline (Kantata SX, Workday, BambooHR) |

<details>
<summary><b>📚 Verified prior-art sources (click to expand)</b></summary>

1. Job Skill Extraction via LLM-Centric Multi-Module Framework (arXiv, Apr 2026): https://arxiv.org/pdf/2604.21525
2. Automated Skill Decomposition Meets Expert Ontologies (arXiv, Oct 2025): https://arxiv.org/html/2510.11313v1
3. Scalable Conversational Assessment: Chat-Based Exams with a Two-Agent LLM Pipeline (arXiv, Nov 2026): https://arxiv.org/html/2611.17220v1
4. The Comprehension Gap in LLM-Assisted Software Development (arXiv, Nov 2026): https://arxiv.org/html/2611.24216v1
5. CivicWorkOS: Capability-Preserving Adaptive Task Allocation (Frontiers in Neurorobotics, 2026): https://www.frontiersin.org/journals/neurorobotics/articles/10.3389/fnbot.2026.2033135/full
6. Conditional Automation and Operational Continuity (Preprints.org, Oct 2026): https://www.preprints.org/manuscript/202610.2132
7. Align My Curriculum (ResearchGate, May 2019): https://www.researchgate.net/publication/332970708_Align_My_Curriculum_A_Framework_to_Bridge_the_Gap_between_Acquired_University_Curriculum_and_Required_Market_Skills
8. Insights from Industry Practitioners to Prepare Software Engineers in the Age of GenAI (arXiv, Apr 2026): https://arxiv.org/html/2604.06342v1
9. Comparing AI-Based Approaches to Candidate Screening (ResearchGate, Jul 2026): https://www.researchgate.net/publication/410741090_Comparing_AIbased_approaches_to_candidate_screening_recommendations_for_policy_and_regulation
10. Workday Skills Cloud & Talent Marketplace: https://www.workday.com/en-us/products/human-resource-management/skills-cloud.html
11. Fuel50 Internal Talent Marketplace: https://fuel50.com/blog/internal-talent-marketplace-platforms and https://fuel50.com/fuel50-vs-gloat
12. Eightfold Career Hub visibility controls (Sep 2026): https://community.eightfold.ai/have-a-question-115/how-to-restrict-users-of-career-hub-of-their-ability-to-search-other-employees-and-view-their-personal-details-4563
13. Kantata SX resource staffing and soft booking: https://www.kantata.com/demo-video/kantatasx/resource-staffing-and-planning
14. Open-source multi-ATS job aggregators: https://github.com/Riley-Dorrington/job-board-aggregator and https://github.com/strelov1/freehire

</details>

---

## 🧠 The Local AI Engine

SkillLoopAI runs a **fine-tuned `Qwen3-4B-Instruct-2507`** (`Q4_K_M`, ~2.5 GB) locally through Ollama. `OllamaSkillIntelligenceProvider` is the `@Primary` provider and degrades gracefully when the model is offline.

```mermaid
flowchart LR
    IN["Resume · JD · live listings · claims"] --> O{"Ollama<br/>reachable?"}
    O -- yes --> S["skillloop SLM<br/>Qwen3-4B Q4_K_M"]
    O -- no --> G{"Gemini key<br/>configured?"}
    G -- yes --> GM["Gemini Flash-Lite<br/>REST API"]
    G -- no --> H["Deterministic<br/>Java heuristics"]
    S --> V["Verbatim evidence_quote filter<br/>drops anything not in the source text"]
    V --> OUT["Strict JSON result"]
    GM --> OUT
    H --> OUT
    style S fill:#0e1a30,stroke:#22d3ee,color:#e6edf7
    style V fill:#0e1a30,stroke:#34d399,color:#e6edf7
    style GM fill:#0e1a30,stroke:#818cf8,color:#e6edf7
    style H fill:#0e1a30,stroke:#64748b,color:#e6edf7
```

| Task | Input | Strict JSON output |
| :-- | :-- | :-- |
| `extract` | Resume text | `claims[]` with `skill`, verbatim `evidence_quote`, `confidence`; abbreviations normalized (`K8s` → Kubernetes) |
| `jd` | Job description | `required[]`, `preferred[]`, `proficiency`, `experience_years`. Returns **empty arrays** when no skills are stated |
| `rank` | Target company, role query, real open job titles | `interpreted_intent`, `ranked_indices[]`. Rejects false substring matches (`"Oswestry"` for `SWE`) |
| `diagnose` | Claims with verification status and freshness vs role skills | 2-sentence evidence-grounded gap diagnosis. Never calls an unverified skill verified |

### Set up the local model

Model weights are excluded from GitHub (100 MB limit).

```bash
# 1. Install Ollama from https://ollama.com/download
# 2. Put Qwen3-4B-Instruct-2507.Q4_K_M.gguf next to ml/Modelfile, then:
cd ml
ollama create skillloop -f Modelfile

# 3. Optional: try the 4 trained prompts standalone
pip install requests
python use_skillloop.py
```

Start Spring Boot and it warms up `skillloop` automatically at `http://localhost:11434/api/chat` (`num_ctx: 2048`, `think: false`). Configure with `SKILLLOOP_OLLAMA_ENABLED`, `SKILLLOOP_OLLAMA_URL`, `SKILLLOOP_OLLAMA_MODEL` and `SKILLLOOP_OLLAMA_TIMEOUT`. The fine-tuning notebook is `ml/skillloopai.ipynb`.

---

## 🧪 Tests & Benchmarks

All numbers below come from commit **`7be6a17`** on **Java 21 / Spring Boot 3.4.2**, using a freshly packaged single-server JAR on a clean H2 database. The test machine had no GPU or Ollama daemon, so live HTTP benchmarks ran in **deterministic Java heuristic fallback mode** (Ollama and Gemini offline).

### ✅ Build & test verification

| Metric | Old baseline | Commit `7be6a17` | Notes |
| :-- | :-- | :-- | :-- |
| **Backend JUnit 5 suite** | 38 / 38 (33.22 s) | **73 / 73 (100%) in 37.01 s** | 20 test classes: soft-lock, defense gate, half-life, Ollama unit, live ATS, PostgreSQL DDL and more |
| **Frontend build** (`tsc` + Vite 8.3.7) | 1,685 modules, 1.94 s | **1,685 modules, 0.88 s** | JS 292.35 kB (90.37 kB gzip), CSS 76.76 kB (13.31 kB gzip), HTML 2.39 kB |
| **Flyway V1–V10 migration** | not benchmarked | **10 / 10 in 0.220 s** (PostgreSQL mode) / **0.203 s** (H2) | Cold boot with `spring.jpa.hibernate.ddl-auto=validate` |

<details>
<summary><b>🗂️ Test classes (20)</b></summary>

| Area | Test classes |
| :-- | :-- |
| **API & security integration** | `SkillloopApiIntegrationTest`, `PersonalApiIntegrationTest`, `AcademicApiIntegrationTest`, `SecurityHardeningIntegrationTest`, `Batch1AuditFixIntegrationTest`, `SkillloopBackendApplicationTests` |
| **Bench, capacity & decay** | `BenchIntegrationTest`, `BenchCapacityIntegrationTest`, `BenchSoftLockLockingTest`, `CapabilityHalfLifeIntegrationTest` |
| **Defense-of-Work gate** | `DefenseGateIntegrationTest` |
| **AI & skills** | `OllamaSkillIntelligenceProviderTest`, `ExtractionEvaluationTest`, `SkillGapAnalysisServiceTest`, `LiveJobListingServiceTest` |
| **Training & outcomes** | `TraineeServiceTest`, `CertificationAndAssessmentServiceTest`, `EmploymentFollowUpServiceTest`, `EmploymentVerificationServiceTest` |
| **Database compatibility** | `PostgreSqlDdlCompatibilityTest` |

</details>

### 🛡️ Policy enforcement, concurrency & security

Every Phase 1–4 invariant and previously reported defect was exercised through **real HTTP calls** against the booted server (port `18090`). Every suite reached **100.0%** pass or block accuracy with **zero HTTP 500 errors**.

<div align="center">
<img src="docs/assets/bench-enforcement.svg" alt="Policy enforcement benchmark results" width="100%"/>
</div>

### 🔒 Bench soft-lock contention (V8)

To prove that `TraineeRepository.findByIdForUpdate` (`PESSIMISTIC_WRITE`) removes double-booking, six simultaneous bursts of 60% soft-lock requests were fired at a 100%-available employee (five 2-thread bursts and one 5-thread burst, releasing the winning lock between bursts).

| Result | Value |
| :-- | :-- |
| Concurrent requests | 15 across 6 bursts |
| Winners (HTTP 200) | **Exactly 1 per burst** (6 total) |
| Blocked (HTTP 400, *Insufficient free capacity*) | 9 |
| **Over-allocation** | **0%** |
| Median / p95 latency | 40.41 ms / 83.97 ms |

```mermaid
flowchart LR
    A["Soft-lock<br/>(row lock)"] --> B["Convert to<br/>assignment"] --> C["Release"] --> D["Expiry<br/>sweep"]
    style A fill:#0e1a30,stroke:#22d3ee,color:#e6edf7
    style B fill:#0e1a30,stroke:#34d399,color:#e6edf7
    style C fill:#0e1a30,stroke:#fbbf24,color:#e6edf7
    style D fill:#0e1a30,stroke:#818cf8,color:#e6edf7
```

The full lifecycle (lock → convert → release → sweep) passed **4 / 4** transitions with HTTP 200.

### ⚡ End-to-end API latency & concurrent load

Latency was measured over 30 sequential requests per endpoint, then a **10-client, 100-request** sustained workload mixed `GET /api/staffing/bench/overview` and `GET /api/claims/me`. All 100 requests succeeded in **0.787 s**.

<div align="center">
<img src="docs/assets/bench-latency.svg" alt="API latency benchmark chart" width="100%"/>
</div>

| Endpoint / workload | Scope | Success | Median / mean (ms) | p95 (ms) |
| :-- | :-- | :-- | :-- | :-- |
| `GET /` (SPA HTML entry) | 30 req | 100% (30 / 30) | 3.82 / 4.53 | 6.56 |
| `GET /api/claims/me` | 30 req | 100% (30 / 30) | 7.54 / 8.07 | 11.04 |
| `GET /api/analytics/company-staffing` | 30 req | 100% (30 / 30) | 11.90 / 12.03 | 18.98 |
| `GET /api/staffing/bench/overview` | 30 req | 100% (30 / 30) | 31.50 / 32.16 | 49.69 |
| **10-client concurrent load** (127.10 req/s) | 100 req in 0.787 s | 100% (100 / 100) | 65.60 / 75.40 | 141.27 |

### 🧠 Local SLM GPU benchmarks (pending)

The fine-tuned `skillloop` model needs a GPU host, so these results are reserved until they are run locally (Qwen3-4B-Instruct-2507 Q4_K_M, `num_ctx: 2048`, `think: false`).

| SLM task | Prompts (N) | Valid JSON (%) | Median latency (ms) | Throughput (tok/s) |
| :-- | :-: | :-: | :-: | :-: |
| Resume skill extraction (`extract`) | ⏳ | ⏳ | ⏳ | ⏳ |
| Structured JD parsing (`jd`) | ⏳ | ⏳ | ⏳ | ⏳ |
| Live ATS intent ranking (`rank`) | ⏳ | ⏳ | ⏳ | ⏳ |
| Evidence-grounded gap diagnosis (`diagnose`) | ⏳ | ⏳ | ⏳ | ⏳ |
| Verbatim filter & SHA-256 cache speedup | ⏳ | ⏳ | ⏳ | ⏳ |

### 🔁 Reproduce the measurements

```bash
# Start the app, then in another terminal:
python reports/measure_results.py http://localhost:8080   # policy, security & analytics -> reports/measurements.json
python reports/measure_load.py    http://localhost:8080   # concurrent load & throughput  -> reports/load_measurements.json
```

---

## 🧰 Tech Stack

<div align="center">

| Layer | Technologies |
| :-- | :-- |
| **Backend** | ![Java](https://img.shields.io/badge/Java_21-ED8B00?style=flat-square&logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.4.2-6DB33F?style=flat-square&logo=springboot&logoColor=white) ![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white) ![JWT](https://img.shields.io/badge/JWT_jjwt_0.12.6-000000?style=flat-square&logo=jsonwebtokens&logoColor=white) ![Hibernate](https://img.shields.io/badge/Spring_Data_JPA-59666C?style=flat-square&logo=hibernate&logoColor=white) ![Swagger](https://img.shields.io/badge/Springdoc_OpenAPI-85EA2D?style=flat-square&logo=swagger&logoColor=black) |
| **Frontend** | ![React](https://img.shields.io/badge/React_19-61DAFB?style=flat-square&logo=react&logoColor=black) ![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=flat-square&logo=typescript&logoColor=white) ![Vite](https://img.shields.io/badge/Vite_8-646CFF?style=flat-square&logo=vite&logoColor=white) ![Tailwind](https://img.shields.io/badge/Tailwind_CSS_v4-06B6D4?style=flat-square&logo=tailwindcss&logoColor=white) ![Three.js](https://img.shields.io/badge/Three.js-000000?style=flat-square&logo=threedotjs&logoColor=white) ![Lucide](https://img.shields.io/badge/Lucide_Icons-F56040?style=flat-square&logo=lucide&logoColor=white) |
| **AI & ML** | ![Ollama](https://img.shields.io/badge/Ollama-000000?style=flat-square&logo=ollama&logoColor=white) ![Qwen3](https://img.shields.io/badge/Qwen3--4B_Q4__K__M-6F42C1?style=flat-square) ![Gemini](https://img.shields.io/badge/Gemini_Flash--Lite-8E75B2?style=flat-square&logo=googlegemini&logoColor=white) ![Jupyter](https://img.shields.io/badge/Jupyter-F37626?style=flat-square&logo=jupyter&logoColor=white) ![Python](https://img.shields.io/badge/Python-3776AB?style=flat-square&logo=python&logoColor=white) |
| **Data** | ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=flat-square&logo=postgresql&logoColor=white) ![H2](https://img.shields.io/badge/H2_Database-0A3D62?style=flat-square) ![Flyway](https://img.shields.io/badge/Flyway_V1--V10-CC0200?style=flat-square&logo=flyway&logoColor=white) |
| **Documents** | ![PDFBox](https://img.shields.io/badge/Apache_PDFBox_3.0.3-D22128?style=flat-square&logo=apache&logoColor=white) ![DOCX](https://img.shields.io/badge/DOCX-ZIP%2FXML_parser-2B579A?style=flat-square) |
| **Testing** | ![JUnit5](https://img.shields.io/badge/JUnit_5-25A162?style=flat-square&logo=junit5&logoColor=white) ![Mockito](https://img.shields.io/badge/Mockito-78A641?style=flat-square) ![Spring Test](https://img.shields.io/badge/Spring_Boot_Test-6DB33F?style=flat-square&logo=spring&logoColor=white) |
| **Build & DevOps** | ![Maven](https://img.shields.io/badge/Maven-C71A36?style=flat-square&logo=apachemaven&logoColor=white) ![Node](https://img.shields.io/badge/Node.js_20+-339933?style=flat-square&logo=nodedotjs&logoColor=white) ![Docker](https://img.shields.io/badge/Docker_3--stage-2496ED?style=flat-square&logo=docker&logoColor=white) ![Git](https://img.shields.io/badge/Git-F05032?style=flat-square&logo=git&logoColor=white) ![GitHub](https://img.shields.io/badge/GitHub-181717?style=flat-square&logo=github&logoColor=white) |

</div>

---

## 🚀 Quick Start

### Prerequisites
- **Java 21 LTS** or higher
- **Node.js 20+** (only needed if you modify the frontend)
- *Optional:* [Ollama](https://ollama.com/download) for the local SLM, a Gemini API key for the cloud fallback

### Optional: enable Gemini
Create a git-ignored `.env` file at the repository root:
```env
GEMINI_API_KEY=your_api_key_here
```
Spring Boot loads it automatically (`optional:file:.env[.properties]`). Never place the key inside `frontend/`.

### Option 1: one-click launch (Windows)
Double-click **`run-app.bat`** (or run `.\run-app.ps1`). It builds `frontend/`, syncs the bundle into Spring Boot's `static/` folder and starts **http://localhost:8080**.

### Option 2: Maven / executable JAR
```powershell
# Run directly (persistent local H2 database, demo data seeded on first launch)
.\mvnw.cmd spring-boot:run

# Or build and run the standalone JAR
.\mvnw.cmd package -DskipTests
java -jar target\skillloop-backend-0.0.1-SNAPSHOT.jar
```
On macOS or Linux use `./mvnw` instead of `.\mvnw.cmd`.

### Option 3: PostgreSQL
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres"
```
Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD` (or edit `application-postgres.properties`). Flyway migrations run in this profile and demo seeding is disabled automatically.

### Option 4: Docker
```bash
docker build -t skillloopai .
docker run -p 8080:8080 \
  -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... -e DB_USER=... -e DB_PASSWORD=... \
  -e SKILLLOOP_JWT_SECRET=<long-random-secret> \
  skillloopai
```
The image builds the React app, packages the JAR, and runs on a slim `eclipse-temurin:21-jre-alpine` base with the `postgres` profile active.

### Run the tests
```bash
./mvnw test          # 73 backend tests (Ollama is disabled automatically for test runs)
npm run lint         # TypeScript type-check
npm run build        # production frontend bundle
```

### Live URLs

| Service | URL |
| :-- | :-- |
| Unified web app | http://localhost:8080 |
| Sign-in & registration | http://localhost:8080/signin |
| Swagger UI | http://localhost:8080/swagger-ui.html |

### Try it in 2 minutes
1. Open the app and either **register** a blank Individual account or pick a **demo profile** on the sign-in page (`dhanush` for an individual, `tcs_recruiter` for an employer, `admin` / `hemanth` for the institute).
2. **As an individual:** upload a resume in *Resume Upload & Check*, review the extracted claims in *Claims & Training*, explore a target role privately (for example `Stripe` · `Software Engineer`), and rehearse a **Defense-of-Work** session before choosing **Submit to Employer**.
3. **As an employer:** create a project in *Staffing & Projects*, add a role with required skills, click **Compare Candidates**, assign training for missing skills, and **Confirm Assignment** with a written rationale. Check the **bench overview** to soft-lock capacity.
4. **As an institute admin:** open *Admin Intelligence*, *Company Analytics* and *Outcomes & Verification* to see scoped KPIs and verification queues.

---

## 🔌 API Overview

Interactive docs live at `/swagger-ui.html`. Route groups:

| Domain | Prefixes |
| :-- | :-- |
| **Auth & users** | `/api/auth`, `/api/admin/users` |
| **Claims & verification** | `/api/claims`, `/api/claim-verifications`, `/api/verifications` |
| **Private workspace** | `/api/private-defense`, `/api/private-exploration`, `/api/learning-progress/me` |
| **Skills & AI** | `/api/skills`, `/api/skill-gap` |
| **Employer staffing** | `/api/staffing`, `/api/staffing/bench`, `/api/employer/employees` |
| **Institute training** | `/api/courses`, `/api/batches`, `/api/enrollments`, `/api/assessments`, `/api/certifications`, `/api/trainees` |
| **Outcomes & insight** | `/api/employment`, `/api/follow-ups`, `/api/recommendations`, `/api/analytics`, `/api/audit-events` |

<details>
<summary><b>🗄️ Database migrations (Flyway V1 → V10)</b></summary>

| Version | Migration |
| :-- | :-- |
| V1 | `init_schema` |
| V2 | `add_trainee_active_and_certification_revocation` |
| V3 | `security_and_constraint_hardening` |
| V4 | `learning_progress` |
| V5 | `learning_progress_status` |
| V6 | `add_enterprise_and_staffing_schema` |
| V7 | `constraints_and_indexes` |
| V8 | `bench_capacity_and_soft_locks` |
| V9 | `capability_half_life_and_rolloff_capture` |
| V10 | `private_defense_of_work_gate` |

</details>

---

## 📁 Repository Structure

```text
PBL_B3_CSE_3B/
├── src/main/java/com/skillloop/   Spring Boot backend (see package map above)
├── src/main/resources/
│   ├── db/migration/              Flyway V1–V10
│   ├── static/                    Built React bundle served by Spring Boot
│   └── application*.properties    Default (H2) and postgres profiles
├── src/test/java/                 20 JUnit 5 test classes (73 tests)
├── frontend/                      React 19 + TypeScript + Vite 8 + Tailwind v4 SPA
│   └── src/{pages,components,engine,services}
├── ml/                            Fine-tuned SLM: Modelfile, notebook, standalone test script
├── reports/                       Benchmark scripts, raw measurements, project vision report
├── docs/assets/                   Logo, banner, 3D architecture and chart SVGs
├── Dockerfile                     3-stage build (frontend, backend, slim runtime)
├── run-app.bat / run-app.ps1      One-click Windows launchers
└── pom.xml                        Maven build (Java 21, Spring Boot 3.4.2)
```

---

## 🧭 Known Limitations & Roadmap

We list these openly because they came out of our own audit.

- **Unverified claims can report `HOT`.** `computeDaysSinceVerified()` currently falls back to `createdAt` when `lastVerifiedAt == null`. Tightening it will close the remaining half-life gap.
- **Empty gap input.** `POST /api/skill-gap/instant` with `requiredSkills: []` returns `0.0%` (`CRITICAL_GAP`) instead of `NO_JD_SKILLS_DETECTED`, unlike the full JD-parsing workflow.
- **SLM GPU benchmarks are pending** (see the table above). Live HTTP results were measured in heuristic fallback mode.
- **Production secrets.** Set `SKILLLOOP_JWT_SECRET` (and database credentials) via environment variables. The development default is for local use only.

---

## 👥 Team

**PBL Project Work (`BCS306`) · Group B3 · Department of Computer Science & Engineering, Section CSE-3B**
**Dayananda Sagar Academy of Technology and Management (DSATM), Bengaluru**
**Project guide:** Dr. Jyothis K P

| Student | USN | Focus area |
| :-- | :-- | :-- |
| **Christo George** | `1DT25CS073` | Frontend UI & 3D campus visualization |
| **Dhanush CS** | `1DT25CS085` | Frontend portals & career-intelligence UX |
| **Harshit Agarwalla** | `1DT25CS110` | Backend core: academic, training & certification |
| **Hemanth V** | `1DT25CS113` | Backend intelligence: employment, verification & analytics |

---

<div align="center">

<img src="docs/assets/logo-mark.svg" alt="SkillLoopAI" width="64"/>

**SkillLoopAI** · built at DSATM, Bengaluru

*Verified capability. Private growth. Closed loop.*

</div>
