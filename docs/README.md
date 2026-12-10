# Vault (Partner Finance Manager) — Documentation Pack

This directory contains the complete, build-ready documentation suite for **Vault** (Partner Finance Manager), an Android application and FastAPI backend for managing a private partner-pooled lending business (~40 partners, ~400 customers).

## Tech Stack
- **Mobile App:** Android (Kotlin + Jetpack Compose, Min SDK 26 / Android 8.0+)
- **Authentication:** Firebase Authentication (Google Sign-In) + Android Biometric/PIN App Lock
- **Backend:** FastAPI (Python)
- **Database:** PostgreSQL (all monetary values stored as `BIGINT` in **paise**, 1 INR = 100 paise)
- **File Storage:** Firebase Storage or S3-compatible bucket (photos, ID proofs, PDF reports)
- **Notifications (Phase 2):** Firebase Cloud Messaging (FCM)
- **AI Layer (Phase 3):** LLM API with read-only function calling

## Document Index

| # | Document | Purpose |
|---|---|---|
| 0 | [Architecture.md](./Architecture.md) | Architecture currently implemented in the Android app, including startup, local unlock, screen navigation, and data flow |
| 1 | [01-BRD.md](./01-BRD.md) | Business Requirements Document: vision, scope, objectives, stakeholders, requirements, constraints, glossary |
| 2 | [02-SRS.md](./02-SRS.md) | Software Requirements Specification: Phase 1 MVP & Phases 2–4 functional/non-functional requirements & acceptance criteria |
| 3 | [03-Business-Rules-and-Formulas.md](./03-Business-Rules-and-Formulas.md) | Exact formulas for share %, available balance, simple interest, profit split, rating score, and payment allocation |
| 4 | [04-Data-Model.md](./04-Data-Model.md) | Complete PostgreSQL DDL schema, indexes, relationships, and constraints |
| 5 | [05-API-Specification.md](./05-API-Specification.md) | REST API endpoints (`/api/v1`), auth headers, request/response JSON contracts |
| 6 | [06-UI-UX-and-Screen-Map.md](./06-UI-UX-and-Screen-Map.md) | Navigation, design rules, and mapping of all 40 Stitch UI screens to Jetpack Compose |
| 7 | [07-Security-Compliance-and-Test-Plan.md](./07-Security-Compliance-and-Test-Plan.md) | Security controls, Indian compliance checklist, and test plan (TC-01 to TC-08) |
| 8 | [08-Roadmap-and-Build-Order.md](./08-Roadmap-and-Build-Order.md) | Sprint plan (Phase 0 to Phase 4), risks, open questions, and recommended build order |

## Recommended Build Order (Phase 1 MVP)
1. **Database Schema & Migrations:** Apply [04-Data-Model.md](./04-Data-Model.md) in PostgreSQL (via Alembic).
2. **Backend API & Unit Tests:** Implement FastAPI endpoints in [05-API-Specification.md](./05-API-Specification.md) and unit tests for all formulas in [03-Business-Rules-and-Formulas.md](./03-Business-Rules-and-Formulas.md).
3. **Android App Screens:** Build Jetpack Compose screens following [06-UI-UX-and-Screen-Map.md](./06-UI-UX-and-Screen-Map.md).
4. **Audit Log & Backup Export:** Wire write-only `audit_logs` and full JSON/CSV backup export.
