# SkillLoop AI — Frontend SPA

React 19 + TypeScript + Vite 8 + Tailwind CSS v4 frontend for **SkillLoop AI** (BCS306 PBL Project Work, Group B3, Dept. of CSE, DSATM Bengaluru).

## Key Features
- **Interactive 2D HTML5 Canvas Frame-Sequence Skyline (SkylineHomePage.tsx)** with day/night switching
- **Three Role-Scoped Portals:** Individual (Trainee), Employer / Manager, and Institute (Admin / Staff)
- **Live Company & Role Lookup**, Resume Upload & ATS Completeness Checker, Skill Claims & Verification Queue, Private Career Exploration, Employer Staffing & Training Loop, and Scoped Analytics

## Prerequisites
- Node.js >=20.19 (or >=22.12)

## Commands
```bash
npm ci --legacy-peer-deps
npm run dev      # Dev server on http://localhost:3000 (proxies /api to :8080)
npm run lint     # TypeScript typecheck (tsc --noEmit)
npm run build    # Production bundle in dist/ (served by Spring Boot static/)
```