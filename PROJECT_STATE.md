# PROJECT_STATE.md — Insurance Platform

> Single source of truth. Read before every work session; update after every task.
> If a change conflicts with this file, update this file first and log why.

## 1. Goal
An independent property & casualty insurance platform (policy, billing, claims, reporting)
built with clean modular Java and solid SQL, proven by four measured engineering outcomes:

| # | Outcome | Proves | Source |
|---|---------|--------|--------|
| 1 | Loss-ratio report time before → after indexing (1M policies, 300K claims) | SQL performance | `db/benchmarks/` + EXPLAIN ANALYZE |
| 2 | 0 rupee billing discrepancies across 100,000 random premiums × 2 plans | Monetary correctness | `InstallmentPropertiesTest` (seeded random) |
| 3 | 0 lost updates with 50 concurrent edits | Transactions / concurrency | `LostUpdateTest` (Testcontainers PostgreSQL) |
| 4 | PIT mutation score | Test quality | `mvn verify` report |

Out of scope for v1: ML, Home product, microservices, message brokers, full auth.
In scope from day one: Docker reproducibility, one command (`mvn verify`) that runs all tests, and a live deploy at every milestone (§6b).

## 2. Locked decisions
- One repo `insurance-platform/` with two apps, `backend/` and `frontend/`, talking only via REST (`/api/v1/...`).
- Backend (minimal): Java 21 target (runs on 25), Spring Boot 4 (Web, Data JPA, Validation, Actuator), PostgreSQL, Flyway. Tests: JUnit (6, via Spring Boot) + AssertJ, Testcontainers 2, PIT. Nothing else. (jqwik dropped: not on JUnit Platform 6.)
- Backend style: modular monolith, feature-first packages, 4 layers per module.
- Frontend (minimal): React + TypeScript + Vite + React Router, plain CSS with design tokens. No UI kit, no data-fetching library. UI reference: Design canvas "Insurance platform UI" (Dashboard, New quote, Policy detail, Claims).
- Palette: navy #001D39 (sidebar, ink), deep blue #0A4174 (primary buttons, links), #49769F, teal #4E8EA2 / #6EA2B3, sky #7BBDE8 (charts), pale #BDD8E9 (sidebar text). Derived: ground #F3F7FA, borders #DCE6EE, success text #1F5566. Red #A12A2A / amber #8A5A00 kept only for warnings.
- Product: Auto only in v1.
- Money: `BigDecimal` via `shared/money/Money`, never `double`.
- Base package: `com.palak.insurance`.
- Integration tests run on real PostgreSQL (Testcontainers), not H2.
- Project location on user's PC: **TBD (waiting for path)**.

## 3. Architecture rules (non-negotiable)
1. Modules: `policy`, `billing`, `claims`, `reporting`, `shared`.
2. Layers per module: `api` → `application` → `domain`; `infrastructure` implements persistence.
3. `domain` has no Spring web / HTTP imports.
4. Modules never touch another module's tables or repositories; they talk only through public application services or domain events.
5. Controllers return DTOs, never entities.
6. Every status change goes through a state machine (`PolicyStatus`, `ClaimStatus`, `InvoiceStatus`).
7. Optimistic locking (`@Version`) on Policy and Claim.
8. Schema only via Flyway migrations. No `ddl-auto=update`.
9. Frontend: all HTTP calls in `features/*/api/*.ts` through `shared/api/httpClient.ts`; pages never call `fetch` directly.
10. `ModuleBoundaryTest` (no extra library) fails the build if a module imports another module's api/domain/infrastructure, if domain imports web/repository code, or if shared imports a module.
11. Exception: `reporting` may run read-only SQL across tables (reports are aggregations); it owns no tables.

## 3b. OOP rules (applied where they earn their place, never for show)
- **Encapsulation**: entities have private fields and no public setters. State changes only through behaviour methods that enforce rules (`policy.quote(premium)`, `policy.issue(date)`, `claim.approve(amount, limit)`). Collections returned unmodifiable.
- **Rich domain, tell-don't-ask**: rules live in the domain objects, not in services. Services orchestrate (load → call domain method → save → publish).
- **Value objects (immutable records, validated in the constructor)**: `Money`, `PolicyNumber`, `CoverPeriod` (start < end, `covers(date)`), `PremiumBreakdown`, `RiskProfile`.
- **Abstraction**: `RatingStrategy` interface; repositories as interfaces; controllers see services, never repositories.
- **Polymorphism**: rating strategy picked by product type at runtime (`Map<ProductType, RatingStrategy>`); `PaymentPlan` enum with behaviour (`split(Money)`); exception handler maps by exception type.
- **Inheritance, sparingly**: `BaseEntity` (`@MappedSuperclass`: id, version, createdAt); exception hierarchy `BusinessRuleException` → `InvalidTransitionException`, `NotCoveredException`, `LimitExceededException`. Otherwise **composition over inheritance**: Policy HAS-A Driver, Vehicle, CoverPeriod, Premium.
- **SOLID**: S – one reason to change per class (Policy = rules, RatingStrategy = pricing, Mapper = conversion, Service = orchestration). O – new product = new strategy class, no edits. L – every RatingStrategy passes one shared contract test. I – small interfaces. D – constructor injection of interfaces.
- **equals/hashCode**: value objects by value (records); entities by id.
- **Not forced**: reporting = plain SQL into records; DTOs = records; no interface with a single implementation unless swapping is real; no hierarchy deeper than 2.

## 4. Event and transaction guarantees
- `PolicyIssued` is a Spring application event; no broker.
- Billing handles it in the **same transaction** as issuing: if invoice generation fails, the issue rolls back. Tested.
- Invoice generation is **idempotent**: unique constraint on `(policy_id, installment_no)`; a repeated event creates no duplicates. Tested.
- All monetary writes are transactional; no partial invoice sets can exist.

## 5. Domain rules
- Policy lifecycle: DRAFT → QUOTED (re-quote allowed) → BOUND → ISSUED → CANCELLED | EXPIRED.
- Cancellation records a `cancellation_date`; cover ends on that date.
- Rating: premium = base ₹12,000 × driver-age factor (<25: 1.50, >60: 1.20) × vehicle-age factor (>10 yrs: 1.15) × (1 + 0.25 × accidents). Returns a breakdown, not just a total.
- Issue: cover from effective date to +1 year, policy number `POL-000001`, publishes `PolicyIssued`.
- Billing: 1 (ANNUAL) or 12 (MONTHLY) invoices; remainder on the last; sum == premium exactly.
- **Coverage is judged on the date of loss**: a claim is valid if loss date ≥ effective date and < min(expiry date, cancellation date), and not in the future. A policy cancelled today still covers a loss from before cancellation.
- Claims: REPORTED → APPROVED → PAID → CLOSED, or REPORTED → DENIED → CLOSED (denied claims are never paid).
- Approve ≤ claimed amount and ≤ coverage limit.
- Reporting: loss ratio = claims paid ÷ premium (simplified; earned premium is a later improvement).

## 6. Milestones and tasks (each task: acceptance criteria + its own tests)

Legend: [x] verified on user's machine · [~] code complete, verified in Claude's workspace where possible, awaiting user's `mvn verify` · [ ] not started
- [~] **S0 Foundation**
  - [x] FND-01 Verify Java 21+ and Maven on user's machine
  - [~] FND-02 Repo layout, docker-compose (PostgreSQL), README run steps
  - [x] FND-03 Backend boots; Flyway V1; Testcontainers base test
  - [x] FND-04 Module boundaries enforced by ModuleBoundaryTest
  - [~] FND-05 Frontend boots; Vite proxy to backend; app shell + design tokens
  - [~] FND-06 docs/: requirements.md, domain-rules.md, api-contracts.md, design.md, architecture.md
  - [~] FND-07 Multi-stage Dockerfile (React build served by Spring Boot)
- [~] **S1 Policy**
  - [x] POL-01 Domain model + state machine (unit tests)
  - [x] POL-02 Rating engine + premium breakdown (unit tests)
  - [x] POL-03 Submission API + persistence (integration tests)
  - [x] POL-04 Quote / bind / issue / cancel APIs (integration + LostUpdateTest)
  - [~] POL-05 Frontend: quote wizard, policy list, policy detail with lifecycle actions
  - [ ] POL-06 Review + regression
- [~] **S2 Billing**: event-driven invoices, idempotency, rollback test, payment API, property-style tests, invoices UI, review
- [~] **S3 Claims**: FNOL with loss-date coverage check, approve / deny / pay / close, rule tests, claim concurrency test, claims UI, review
- [~] **S4 Reporting**: loss-ratio + KPI endpoints, SQL correctness tests, data generator, index benchmark, dashboard UI, review
- [ ] **S5 Verification**: PIT report, consolidated measurements
- [~] **S6 Portfolio readiness**: architecture diagrams, screenshots, reproducible benchmark steps, metrics-report.md, README

## 6b. Deployment checkpoints (Claude stops after each; user deploys and verifies)

Topology (minimal): ONE Docker image (multi-stage: build React, then Spring Boot serves it) on one container host, plus managed PostgreSQL. Same origin, no CORS. Check current free-tier limits when choosing.
Config only via environment variables: `DB_URL`, `DB_USER`, `DB_PASSWORD`. No secrets in the repo.

| After | Deploy | Verify before moving on | Send Claude |
|-------|--------|-------------------------|-------------|
| **S0** | **Walking skeleton**: push repo; backend container + empty DB + frontend shell, live | Frontend page calls `/api/v1/health` → shows "UP"; Flyway V1 applied on hosted DB; `mvn verify` green locally | Live URL, any env error |
| **S1** | Policy slice | Create → quote → bind → issue in the live app; premium breakdown correct; refresh keeps data | Screenshot of issued policy, any error |
| **S2** | Billing | Migration V2 runs on a DB that **already has S1 data**; issuing creates invoices; pay works | Invoice screenshot; migration log |
| **S3** | Claims | FNOL rejects a loss outside cover; full claim flow works; denied claim closes without payment | Two screenshots (rejected + closed) |
| **S4** | Reporting + dashboard with a **small demo dataset (~5K policies)** | Dashboard loads < 2 s; loss ratio matches a hand-checked SQL query | Dashboard screenshot |
| **S5** | No new deploy; measurements run **locally** | Benchmarks + PIT reproducible from README commands | Measured numbers |
| **S6** | **v1.0.0 release**: git tag, final deploy, demo data reset script | Fresh visitor can run the full flow from the README link; cold start noted | Final URLs |

Rules:
- Every deploy = a git tag (`v0.1.0` after S0 … `v1.0.0` after S6). Rollback = redeploy the previous tag.
- Never edit an applied Flyway migration; fix forward with a new `V<n>`.
- Big dataset, index benchmarks and load tests never run against the free hosted DB/app (noisy numbers, abuses shared tiers).
- `/api/v1/health` (Spring Actuator) is the host's health check from S0.

## 7. Working agreement
1. Implement one task.
2. User runs `mvn` / `npm` locally (Claude's workspace can't download Maven packages) and pastes results.
3. Independent review against the acceptance criteria and the rules in §3–5.
4. Fix defects, re-run the full test suite.
5. Tick the task here and add a log line. Then the next task.
- Tests are written with each task, never postponed.
- Outcome numbers = only what the user actually measured.

## 8. Log
- 2026-12-20: Plan agreed. Decisions locked (React+TS, one repo / two apps, Auto only).
- 2026-12-20: Review adopted: tests per task, loss-date coverage incl. cancellation date, transactional + idempotent billing events, Testcontainers PostgreSQL, design docs before frontend, review step per task, milestones split into tasks. Waiting for folder path to start FND-01.
- 2026-12-20: Added deployment checkpoints (§6b): walking-skeleton deploy after S0, deploy + verify after every milestone, tags + fix-forward migrations, benchmarks local only.
- 2026-12-20: Stack cut to minimum (dropped TanStack Query, UI kit, ArchUnit, JaCoCo, k6, separate frontend host, CI). Single-image deploy. UI mockups made for review.
- 2026-12-20: Navy/blue palette applied to the UI canvas.
- 2026-12-20: Added §3b OOP rules (encapsulation, value objects, strategy polymorphism, sparing inheritance, SOLID, what not to force).
- 2026-12-20: Full codebase written (S0–S4 code, S5 harness, S6 docs). Verified here: domain compiles and core rules run; frontend type-checks and builds; migrations, seed (1M/300K), reporting SQL and benchmark run on PostgreSQL 16. Not verifiable here (Maven Central blocked): Spring wiring, JPA validation, Testcontainers tests, PIT. Next: user runs `mvn verify` and pastes results.
- 2026-12-20: `mvn verify` BUILD SUCCESS on user's machine (Windows 11, JDK 21.0.13, Maven 3.10.3, Spring Boot 4.1.3, Docker Desktop). 98 tests, 0 failures: 84 unit/property/architecture + 14 integration on Testcontainers PostgreSQL 17 (incl. LostUpdateIT, IssueRollbackIT, ReportingIT). Next: run backend + frontend locally, then S0 deploy checkpoint.
- 2026-12-20: Added explainable risk scoring (advisory). Claims: ClaimRiskAssessor (4 signals, 0–100, LOW/MEDIUM/HIGH, fast-track flag), stored at intake via V5 migration. Policies: pricing risk from combined rating factor. UI: RiskMeter on claim detail and price breakdown, risk badges in queue and dashboard (riskiest first). Tests: ClaimRiskAssessorTest, ClaimFlowIT triage cases, pricing risk cases. Awaiting user mvn verify.
- 2026-12-20: S0 deploy done. One free Render web service (Docker image, render.yaml) + Neon Postgres (Singapore, direct connection, pool size 5). Flyway V1-V5 applied on hosted DB. Demo data loaded with db/seed/demo-seed.sql: 5,000 policies, 1,497 claims, risk scored (LOW 1,047 / MEDIUM 444 / HIGH 6). Next: verify full flow on the live URL, tag v0.1.0.
