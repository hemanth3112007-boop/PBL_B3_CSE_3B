# SkillLoop AI — Workforce Capability, Staffing & Employment Outcomes Platform

> **PBL Project Work (`BCS306`) — Group B3**  
> **Department of Computer Science & Engineering, Section CSE-3B**  
> **Dayananda Sagar Academy of Technology and Management (DSATM), Bengaluru**  
> **Project Guide:** Dr. Jyothis K P

---

## 👥 Team Members (Group B3)

| Student Name | USN | Focus Area |
| :--- | :--- | :--- |
| **Christo George** | `1DT25CS073` | Frontend UI & 3D Campus Visualization |
| **Dhanush CS** | `1DT25CS085` | Frontend Portals & Career Intelligence UX |
| **Harshit Agarwalla** | `1DT25CS110` | Backend Core (Academic, Training & Certification) |
| **Hemanth V** | `1DT25CS113` | Backend Intelligence (Employment, Verification & Analytics) |

---

## 🎯 Problem Statement & Vision

SkillLoop AI connects **individual career growth**, **employer project staffing**, and **institutional training improvement** across two strictly separated organizational scopes (`INSTITUTE` and `COMPANY`) and three backend-enforced data boundaries:

1. **Employer-Visible Record**: `EmployeeProfile` projections, explicitly submitted `SkillClaim`s, `Evidence`, `VerificationRequest`s, and `Certification`s.
2. **Private Employee Workspace**: `TargetRole`s, `PrivateExploration` analyses, and `LearningProgress` — strictly resolved from the employee's JWT and **never** readable by employer or manager tokens (`403 Forbidden`).
3. **Employer Records**: `Project`s, `ProjectRole`s, `StaffingComparison`s, `AssignedTraining`, `Assignment` decisions, and `AuditEvent` logs.

```mermaid
flowchart LR
    A["1. Resume & Claims (Private)"] --> B["2. Explicit Submit & Verify"]
    B --> C["3. Employer Staffing Comparison"]
    C --> D["4. Assigned Training & Evidence"]
    D --> E["5. Manager Review & Assignment"]
    E --> F["6. Scoped Analytics & Curriculum Loop"]
```

---

## 🖥️ Three-Portal Architecture (Single Unified App on Port `8080`)

### 1. Individual Portal (Employee & Trainee)
* **Blank-Slate Registration**: Self-registration creates a clean account with no seeded demo data, no hardcoded district/gender, and no automatic organization memberships.
* **Resume Upload & AI Extraction (`.pdf`, `.docx`, `.txt`, `.md`)**:
  * Server-side parsing via **Apache PDFBox** (`.pdf`) and **ZIP/XML** (`.docx`), with **Gemini AI** (`SkillIntelligenceProvider` using `gemini-flash-lite-latest`) and deterministic regex fallback.
  * Extracted skills materialize as `PRIVATE` `SkillClaim`s with source, proficiency, model version, and extraction confidence (`GET/PUT /api/skills/my-resume`, `/api/claims/me`).
* **Claims, Evidence & Explicit Visibility Gate**: Review/correct claims, attach supporting evidence, request verification (`CLAIMANT_SUPPLIED`, `ISSUER_DOMAIN_VERIFIED`, `INSTITUTE_REGISTRY`), and explicitly **Submit to Employer** or **Withdraw** (withdrawal is blocked once cited in a completed assignment).
* **Private Career Exploration & Bridge Roadmap**: Compare skills privately against target company roles (`/api/private-exploration/**`) with decomposed matched/missing/uncertain requirements, a transparent `readinessFormula`, staleness detection, and `NOT_STARTED` → `IN_PROGRESS` → `COMPLETED` roadmap tracking.
* **Employer-Assigned Training & Longitudinal Follow-Ups**: View project-linked training rationales and deadlines, submit completion evidence, and answer 3/6/12-month follow-ups (`EN` / `HI` / `KN`).

### 2. Employer Portal (Manager & Company)
* **Projects & Role Requirements**: Define projects, team sizes, and role skill/availability requirements (`/api/staffing/projects`).
* **Decomposed Candidate Comparison**: Compare candidates strictly on `EMPLOYER_VISIBLE` claims and verified evidence — showing matched, missing, and uncertain requirements plus the exact readiness formula (no unexplained black-box ranking).
* **Assigned Training & Evidence Review**: Assign targeted training for missing skills; approving submitted completion evidence updates the employee's `EMPLOYER_CONFIRMED` skill eligibility immediately.
* **Audited Staffing Decisions**: Confirm assignments with written rationale; all profile views, comparisons, and decisions are recorded in `AuditEvent` (`/api/audit-events`).

### 3. Institute Portal (Admin & Staff)
* **Courses, Batches & Cohorts**: Manage courses, batches, enrollments, assessments, certifications, and consent-preserving CSV bulk imports.
* **Verification Queue**: Review pending claims and employment verifications with full `VerificationStatusHistory`, conflict flags, and human-only approval rules (AI cannot mark claims verified, and claimant-supplied emails cannot reach `INDEPENDENTLY_CORROBORATED`).
* **Scoped Analytics & Small-Group Suppression**: Separate `INSTITUTE` and `COMPANY` analytics (`/api/analytics/scoped-overview`, `/api/analytics/company-staffing`) with small-group suppression (`< 5` records) and reviewable curriculum recommendations (`PROPOSED` → `UNDER_REVIEW` → `APPROVED` → `IMPLEMENTED`).
* **Privacy-Preserving Credential Verifier**: Publicly verify certificates via `/api/certifications/verify/{certificateNumber}` with no PII exposed.

---

## 📖 How to Use the Web App

1. **Open the App**: Start the server and go to **`http://localhost:8080`** (3D Campus landing page) or **`http://localhost:8080/signin`**.
2. **Sign In or Register**:
   * Click **New User (Register)** to create a brand-new blank Individual account, **or** select a local demo profile on the Sign-In page.
   * Users with multiple memberships see a portal switcher (**Individual** / **Employer** / **Institute**) in the sidebar; single-role accounts only see their authorized portal.
3. **As an Individual (`dhanush` or a new user)**:
   * Go to **Resume Upload & Check** to upload a `.pdf`/`.docx`/`.txt`/`.md` resume and review extracted fields.
   * Go to **Claims & Training** to inspect your `SkillClaim`s, correct proficiency, attach evidence, request verification, or click **Submit to Employer** on skills you want employers to see.
   * Go to **Private Role Matching** to explore target roles (e.g., `Stripe` · `Software Engineer`) privately — your searches and gap analyses stay invisible to employers.
   * Check **Employer-Assigned Training** inside **Claims & Training** to submit completion evidence for any manager-assigned training.
4. **As an Employer / Manager (`tcs_recruiter`)**:
   * Open **Staffing & Projects** to create a project and add a role with required skills.
   * Click **Compare Candidates** on a role to inspect each candidate's `EMPLOYER_VISIBLE` claims, missing skills, and readiness formula.
   * Click **Assign Training** next to any missing skill, review submitted training evidence when it arrives, and click **Confirm Assignment** with a rationale.
5. **As an Institute Admin (`admin` or `hemanth`)**:
   * Use **Admin Intelligence** and **Company Analytics** to inspect scoped KPIs, **Trainees & Cohorts** for academic/CSV management, and **Outcomes & Verification** to adjudicate verification requests.

---

## 🛠️ Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21 LTS, Spring Boot 3.4.2, Spring Web, Spring Security + JWT (`jjwt 0.12.6`), Jakarta Bean Validation |
| **AI Intelligence** | Gemini REST API (`gemini-flash-lite-latest` via Java `HttpClient`) + deterministic heuristic fallback |
| **Data & Migrations** | Spring Data JPA, Hibernate, persistent H2 for local development, PostgreSQL + Flyway for production |
| **Document Parsing** | Apache PDFBox `3.0.3` (`.pdf`), ZIP/XML (`.docx`) |
| **API Docs** | Springdoc OpenAPI 3.1 / Swagger UI |
| **Frontend** | React 19, TypeScript, Tailwind CSS v4, Vite 8, Three.js, Lucide Icons |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`38` automated tests including privacy-boundary & extraction evaluation) |

---

## 🚀 Quick Start (Single Unified Server)

### Prerequisites
* **Java 21 LTS** or higher
* **Node.js 20+** (only needed if modifying frontend source)

### Optional: Enable Gemini AI Extraction
Create a `.env` file at the repository root (git-ignored by `.gitignore`) with your Google AI Studio key:
```env
GEMINI_API_KEY=your_api_key_here
```
Spring Boot loads `.env` automatically via `optional:file:.env[.properties]`. Never place `GEMINI_API_KEY` inside `frontend/`.

### Option 1: 1-Click Launch (Windows)
Double-click **`run-app.bat`** (or run `.\run-app.ps1`).  
It builds `frontend/`, syncs static assets into Spring Boot, and launches **`http://localhost:8080`**.

### Option 2: Run via Maven / Executable JAR
```powershell
# Run directly with Maven (persistent local H2 DB + seeded demo data on first launch)
.\mvnw.cmd spring-boot:run

# Or build and run the standalone JAR
.\mvnw.cmd package -DskipTests
java -jar target\skillloop-backend-0.0.1-SNAPSHOT.jar
```

### Option 3: Run with PostgreSQL
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres"
```
*(Configure `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` via environment variables or `src/main/resources/application-postgres.properties`. Demo seeding is automatically disabled under the `postgres` profile.)*

### Quick Start with Docker
```bash
git clone <your-repo-url>
cd PBL_B3_CSE_3B

# Optional: customize secrets/AI settings (works out of the box without editing)
cp .env.example .env

# Build and start PostgreSQL + SkillLoop AI
docker compose up --build
```
* **Web App:** `http://localhost:8080`
* **Swagger UI:** `http://localhost:8080/swagger-ui.html` (enabled in Compose via `SKILLLOOP_SWAGGER_ENABLED=true`)
* **Health Check:** `http://localhost:8080/actuator/health`
* **Optional local Ollama SLM:** Start with `docker compose --profile ollama up --build` and set `SKILLLOOP_OLLAMA_ENABLED=true` in `.env`.

### Deploy to Render (1-Click Blueprint)
This repository includes a [`render.yaml`](render.yaml) Blueprint that provisions:
* A managed PostgreSQL database (`skillloop-db`)
* The Dockerized web service (`skillloop-app`) built from the root `Dockerfile` with `healthCheckPath: /actuator/health`

To deploy: push the repo to GitHub/GitLab, choose **New → Blueprint** in Render, and select the repository. Render automatically wires `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, and generates `SKILLLOOP_JWT_SECRET`. `GEMINI_API_KEY` is optional (`sync: false`)—leaving it blank falls back cleanly to the built-in Java heuristic extraction engine.

### Run Automated Tests
```powershell
# Backend test suite (38 tests)
.\mvnw.cmd test

# Frontend TypeScript check & production build
npm run lint
npm run build
```

---

## 🔗 Live Application URLs

| Service | URL |
| :--- | :--- |
| **Unified Web Application** | [http://localhost:8080](http://localhost:8080) |
| **Dedicated Sign-In & Registration** | [http://localhost:8080/signin](http://localhost:8080/signin) |
| **Interactive Swagger UI** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| **OpenAPI 3.1 Spec** | [http://localhost:8080/api-docs](http://localhost:8080/api-docs) |
| **H2 Database Console** *(dev profile)* | [http://localhost:8080/h2-console](http://localhost:8080/h2-console) |

---

## 🔐 Demo Accounts & Synthetic Dataset

In local development (non-`postgres` profiles with `skillloop.seed.enabled=true`), `DataInitializer` seeds **clearly labelled synthetic demonstration data** (`demoData = true`), including demo user accounts, organizations (`DSATM Skills Academy` and `TCS Enterprise`), memberships, trainees/employees, job postings, follow-ups, and curriculum recommendations.

Demo credentials are not published in this README; see `DEMO_CREDENTIALS.local.md` in local development or click **New User (Register)** on `/signin` to create a brand-new blank account.

## Reproducibility & Verification

- **Requirements:** Java 21 LTS, Node.js >=20.19 (or >=22.12) for Vite 8 frontend builds, Python 3.10+ for benchmark scripts.
- **Automated Test Suite (45 JUnit 5 tests):**
```bash
./mvnw test
```
- **Frontend Typecheck & Production Build:**
```bash
cd frontend && npm ci --legacy-peer-deps && npm run lint && npm run build
```
- **Live Functional, Security & Load Benchmarks (with server running on :8080):**
```bash
python reports/measure_results.py
python reports/measure_load.py
```