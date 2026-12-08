# SkillLoop AI — Employment Outcomes & Skill-Gap Intelligence Platform

> **PBL Project Work Phase 1 (`BCS306`) — Group B3**  
> **Department of Computer Science & Engineering, Section CSE-3B**  
> **Dayananda Sagar Academy of Technology and Management (DSATM), Bengaluru**  
> **Project Guide:** Mr. Jyothis K P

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

Training institutions reliably capture enrolment, attendance, assessments, and certifications—but **rarely know what happens to graduates after training ends**. Without longitudinal outcome data or systematic comparisons between course syllabi and live employer job requirements, skill gaps go unnoticed and courses cannot improve.

**SkillLoop AI** solves this with a **closed feedback loop** connecting individual trainee career growth with institutional training improvement:

```mermaid
flowchart LR
    A["1. Train & Assess"] --> B["2. Upload Resume (PDF/DOCX)"]
    B --> C["3. Track Outcomes (3/6/12m)"]
    C --> D["4. Verify Evidence"]
    D --> E["5. AI Skill-Gap Diagnosis"]
    E --> F["6. Improve Courses & Measure Next Cohort"]
```

---

## 🖥️ Two-Interface Architecture (Single Unified App on Port `8080`)

### 1. Trainee Portal (Career Intelligence Assistant)
* **Fresh Blank-Slate Onboarding**: New trainees can register with their own name (`New User (Register)`) and start with a clean profile (`0%` readiness, `0` skills) until they upload their resume.
* **Resume Upload & ATS Checker (`.pdf`, `.docx`, `.txt`, `.md`)**:
  * Server-side parsing via **Apache PDFBox** (`.pdf`) and **ZIP/XML extraction** (`.docx`).
  * Extracts skills, education, experience, projects, and certifications, with editable fields to review and save corrections (`GET/PUT /api/skills/my-resume`).
  * Evaluates resume structure & completeness (Email, Phone, Education, Experience, Projects, Skills).
* **Live Company & Role Fetcher**: Enter any company (e.g., `Stripe`, `TCS`, `Google`) and role (e.g., `Software Engineer`, `Data Analyst`) to fetch live requirements from public career boards / web search / employer DB (`POST /api/skills/fetch-company-role`).
* **Personalized Skill-Gap Report & Roadmap**: Compares trainee skills against target job roles and tracks learning priorities (`Not Started` → `In Progress` → `Completed`).
* **Employment Updates & Multilingual Follow-Up Surveys (`EN` / `HI` / `KN`)**: Submit 3, 6, and 12-month employment updates (`POST /api/employment/me`).

### 2. Administrator Portal (Institutional Intelligence)
* **Institutional Analytics Dashboard**: Live KPIs across all trainees, placement rates, longitudinal retention (3m/6m/12m), salary band distribution, district breakdown, and course scorecards.
* **Trainee Management & CSV Bulk Import**: Search/filter trainees by name, ID, email, or district, and bulk-import trainees via CSV (`POST /api/trainees/import-csv`).
* **Outcome Verification Engine**: Tracks verification source (`SELF_REPORTED`, `EMPLOYER_CONFIRMED`, `INDEPENDENTLY_CORROBORATED`), confidence labels, and conflict flags. Non-responders are strictly marked **`OUTCOME_UNKNOWN`**, never unemployed.
* **AI Training Improvement & Cohort Comparison**: Reviewable curriculum recommendations (`PROPOSED`, `UNDER_REVIEW`, `APPROVED`, `IMPLEMENTED`) with measured later-cohort impact comparison.
* **Downloadable CSV Reports**: One-click CSV exports for trainee rosters and course performance scorecards.
* **Public Privacy-Preserving Credential Verifier**: Verify certificates via `/api/certifications/verify/{certificateNumber}` without exposing private PII.

---

## 🛠️ Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21 LTS, Spring Boot 3.4.2, Spring Web, Spring Security + JWT (`jjwt 0.12.6`), Jakarta Bean Validation |
| **Data & Migrations** | Spring Data JPA, Hibernate, persistent H2 for local development, PostgreSQL + Flyway for production |
| **Document & Web Parsing** | Apache PDFBox `3.0.3`, Java `HttpClient` (live role fetcher) |
| **API Docs** | Springdoc OpenAPI 3.1 / Swagger UI |
| **Frontend** | React 19, TypeScript, Tailwind CSS v4, Vite 8, Three.js, Lucide Icons |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`33` automated tests) |

---

## 🚀 Quick Start (Single Unified Server)

### Prerequisites
* **Java 21 LTS** or higher
* **Node.js 20+** (only needed if modifying frontend source)

### Option 1: 1-Click Launch (Windows)
Double-click **`run-app.bat`** (or run `.\run-app.ps1`).  
It launches the unified Spring Boot + React platform on **`http://localhost:8080`** and opens your browser automatically.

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
*(Configure `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` via environment variables or `src/main/resources/application-postgres.properties`.)*

### Run Automated Tests
```powershell
.\mvnw.cmd test
```
The test suite covers authentication, role-based access, trainee management, certification policy rules, verification conflicts, follow-ups, skill-gap matching, personal API access, and CSV consent handling.

The local H2 database is stored under `data/` and persists across restarts. Delete or move that directory only when you intentionally want to reset local records. The PostgreSQL profile uses Flyway migrations and disables demonstration seeding.

The React source lives in `frontend/`. Run `npm run dev` from the repository root for Vite on port 3000; API requests are proxied to the Spring server on port 8080. Run `run-app.bat` or `run-app.ps1` to rebuild and serve the frontend through Spring Boot.

---

## 🔗 Live Application URLs

| Service | URL |
| :--- | :--- |
| **Unified Web Application (Trainee + Admin Portals)** | [http://localhost:8080](http://localhost:8080) |
| **Interactive Swagger UI** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| **OpenAPI 3.1 Spec** | [http://localhost:8080/api-docs](http://localhost:8080/api-docs) |
| **H2 Database Console** *(dev profile)* | [http://localhost:8080/h2-console](http://localhost:8080/h2-console) |

---

## 🔐 Demo Accounts & Synthetic Dataset

The platform automatically seeds **clearly labelled synthetic demonstration data**:
* **105 Synthetic Trainees** (`TRN-2026-001` – `TRN-2026-105`) across 4 courses, 4 batches, and 6 districts
* **6 Employer Job Postings** (TCS, Infosys, Swiggy, Accenture, Zoho)
* **34 Longitudinal Follow-Ups** (3, 6, 12 months) & **20 Employment Verifications**
* **4 Curriculum Improvement Recommendations** (including measured `+22%` cohort outcome)

| Role | Username | Password | Portal |
| :--- | :--- | :--- | :--- |
| **Administrator / Lead Analyst** | `hemanth` | `hemanth123` | Admin Portal |
| **System Administrator** | `admin` | `admin123` | Admin Portal |
| **Demo Trainee (Pre-loaded Resume)** | `dhanush` | `trainee123` | Trainee Portal |
| **Employer / Recruiter** | `tcs_recruiter` | `employer123` | Employer / Role Check |

*(You can also click **New User (Register)** in the Sign In modal to create a brand-new blank Trainee account and test uploading your own PDF/DOCX resume.)*
