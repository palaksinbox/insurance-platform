# Cover — Auto Insurance Platform

A working car-insurance back office: price a policy from the driver's risk, issue it, bill the customer,
and take claims through to payment, with an explainable risk score on every claim and a live
loss-ratio dashboard. Java 21 + Spring Boot modular monolith on PostgreSQL, with a React + TypeScript frontend.

**Live demo:** https://insurance-platform-dvbf.onrender.com
(free hosting: the first visit after a quiet spell takes about a minute to wake up)

<!-- Screenshots: docs/screenshots/*.png, added from the live site -->

---

## Results

Every number below was measured, and each one can be reproduced with a command from this README.

| Outcome | Result | How it is measured |
|---------|--------|--------------------|
| Monthly loss-ratio query on 1,000,000 policies / 299,781 claims | **54.4 ms → 7.2 ms (7.5× faster)**: Seq Scan → Index Only Scan | `EXPLAIN ANALYZE`, `db/benchmarks/loss-ratio-benchmark.sql` |
| Claims of one policy (policy detail page) | **20.3 ms → 0.016 ms** | same benchmark |
| Billing correctness | **0 discrepancies** across 100,000 random premiums × 2 payment plans | `InstallmentPropertiesTest` |
| Concurrent edits | **0 lost updates**: 50 simultaneous edits of one policy → 1 saved, 49 rejected | `LostUpdateIT` on real PostgreSQL |
| Test suite | **132 tests, 0 failures**: 116 unit / property / architecture + 16 integration | `mvn verify` |

### Index benchmark in detail

Data from `db/seed/generate-data.sql` (1,000,000 policies, 299,781 claims). Each query ran three times;
the table shows the third, warm-cache run. Machine: Linux VM, 2 vCPU, 7 GB RAM, PostgreSQL 16.

| Query | Before (no reporting indexes) | After (`V4__indexes.sql`) | Speed-up |
|-------|-------------------------------|---------------------------|----------|
| Q1 · claims paid this month (dashboard KPI) | Parallel Seq Scan, 54.4 ms | Index Only Scan on `(status, loss_date) INCLUDE (approved_amount)`, 7.2 ms | 7.5× |
| Q2 · claims paid per month, last 12 months | Parallel Seq Scan, 86.3 ms | Index Only Scan, 39.2 ms | 2.2× |
| Q3 · all claims of one policy | Parallel Seq Scan, 20.3 ms | Index Scan on `policy_id`, 0.016 ms | ~1,270× |

The selective queries gain the most. Q2 reads about a sixth of the table, so even with an index the
database still has to visit many rows; the covering index helps by never touching the table itself.

---

## How it works

```
POLICY                                   BILLING                         CLAIMS
DRAFT → QUOTED → BOUND → ISSUED ──PolicyIssued──▶ 1 or 12 invoices
         (rating engine prices risk)     (same transaction,              REPORTED → APPROVED → PAID → CLOSED
                                          created exactly once)                  ↘ DENIED ───────────▶ CLOSED
ISSUED → CANCELLED (cover ends on the cancellation date; earlier losses stay covered)
REPORTING: loss ratio, premium written, open claims, quote-to-bind (read-only SQL)
```

### 1. Quote and pricing
A quote takes the driver's age, the vehicle's year, accidents in the last 3 years, the coverage limit
and a payment plan. The rating engine prices it:

**Premium = ₹12,000 × driver factor × vehicle factor × accident factor**, rounded once to the paisa.

| Factor | Value |
|--------|-------|
| Driver under 25 / over 60 / otherwise | 1.50 / 1.20 / 1.00 |
| Vehicle older than 10 years | 1.15 |
| Each accident in the last 3 years | +0.25 |

Example: a 22-year-old with a 2024 car and 1 accident pays 12,000 × 1.50 × 1.00 × 1.25 = **₹22,500**.
The price breakdown shows each factor and a **pricing-risk meter** (LOW below ×1.20, MEDIUM below ×1.80, else HIGH).

### 2. Policy lifecycle
`DRAFT → QUOTED → BOUND → ISSUED`, then `CANCELLED` or `EXPIRED`. No step can be skipped, and the
allowed transitions live in the `PolicyStatus` enum, so an illegal move fails in one place.
Issuing starts one year of cover and assigns a number like `POL-000042`.
Cancelling ends cover on the cancellation date; losses before that date are still covered.

### 3. Billing
Issuing a policy publishes a `PolicyIssued` event. Billing listens **in the same database transaction**:
- ANNUAL → 1 invoice, MONTHLY → 12 invoices a month apart.
- Installments always add up to the exact premium; leftover paise go on the last invoice.
- If billing fails, the policy is not issued either (`IssueRollbackIT`).
- A repeated event creates no duplicates: an existence check plus a unique `(policy_id, installment_no)` constraint (`BillingEventsIT`).

### 4. Claims
A claim is accepted only if the policy covered the **date of loss** (not today's date), and the loss
cannot be in the future. The claims module asks the policy module through its public service and
never reads the policy table.

**Nothing is approved automatically.** An adjuster approves, denies, pays and closes every claim.
Approval is capped at both the amount claimed and the coverage limit, and a denied claim can never be paid.

**Risk triage (advisory).** When a claim is reported it is scored 0–100 from four signals, and the score is stored with it:

| Signal | Points |
|--------|--------|
| Loss within 30 / 90 days of cover starting | +30 / +15 |
| Claimed ≥ 50% / ≥ 20% of the coverage limit | +30 / +15 |
| Reported more than 30 / 7 days after the loss | +20 / +10 |
| 2+ / 1 earlier claims on the policy | +20 / +10 |

0–29 **LOW**, 30–59 **MEDIUM**, 60–100 **HIGH**. LOW claims of ₹10,000 or less are flagged **fast-track eligible**.
The claim screen shows a risk meter with every reason and its points, and the decision queue lists the
riskiest claims first (sorted in the database). The score never changes a claim's status: it helps the
adjuster decide what to look at first.

### 5. Reporting
The dashboard shows loss ratio, premium written, open claims and quote-to-bind rate, plus a six-month
loss-ratio chart against a 70% target.
Loss ratio for a month = claims paid on losses in that month ÷ premium earned that month
(annual premium ÷ 12 for each policy in force).

---

## Architecture

A **modular monolith**: one Spring Boot application split into modules with tested boundaries, and a
React frontend that talks to it only through a versioned REST API (`/api/v1`).

```mermaid
flowchart LR
  subgraph FE[frontend · React + TypeScript]
    P[pages] --> H[useAsync] --> C[features/*/api] --> HC[shared/api/httpClient]
  end
  HC -- REST /api/v1 --> CTRL
  subgraph BE[backend · Spring Boot]
    CTRL[api: controllers + DTOs] --> APP[application: services]
    APP --> DOM[domain: entities, state machines, rules]
    APP --> INF[infrastructure: repositories]
  end
  INF --> DB[(PostgreSQL)]
```

### Modules

| Module | Owns | What other modules may use |
|--------|------|----------------------------|
| `policy` | `policy` table, lifecycle, rating | `PolicyService` (incl. `coverageOn`), `PolicyIssued` event |
| `billing` | `invoice` table | `BillingService` |
| `claims` | `claim` table, risk triage | `ClaimService` |
| `reporting` | nothing (read-only) | `ReportingService` |
| `shared` | `Money`, `PaymentPlan`, `BaseEntity`, `RiskLevel`, errors | everything |

`ModuleBoundaryTest` fails the build if:
1. a module uses another module's internals instead of its `application` or `events` package;
2. `domain` code imports web, repository or application code;
3. `shared` depends on a business module.

`reporting` is the one module allowed to read other modules' tables, and only with SELECT, because reports are aggregations.

### Layers inside each module

| Layer | Responsibility | Example |
|-------|----------------|---------|
| `api` | HTTP only: validate, map to commands, map to DTOs | `PolicyController` |
| `application` | Use cases: load → call domain → save → publish | `PolicyService.issue` |
| `domain` | Business rules and state, no framework logic | `Policy.issue`, `Claim.approve`, `ClaimRiskAssessor` |
| `infrastructure` | Persistence | `ClaimRepository` |

### Object-oriented design

| Concept | Where |
|---------|-------|
| Encapsulation: entities change only through methods that check the rules (no setters) | `Policy`, `Claim`, `Invoice` |
| State machines in enums, one place for allowed transitions | `PolicyStatus`, `ClaimStatus`, `InvoiceStatus` |
| Strategy pattern: one rating class per product, chosen by `RatingEngine` | `RatingStrategy`, `AutoRatingStrategy` |
| Immutable value objects | `Money`, `CoverPeriod`, `PolicyNumber`, `RiskProfile`, `PremiumBreakdown` |
| Inheritance for shared identity and `@Version` | `BaseEntity` |
| Exception hierarchy mapped to HTTP codes | `BusinessRuleException` → 409 / 422, `NotFoundException` → 404 |
| Liskov check: every rating strategy must pass the same contract test | `RatingStrategyContract` (all 42,911 input combinations) |

### Consistency and concurrency
- **One transaction** covers issuing a policy and creating its invoices.
- **Optimistic locking**: every row has a version. An edit carries the version the user loaded, and a stale edit is rejected rather than silently overwriting someone else's change (`LostUpdateIT`).
- **Flyway owns the schema** (`V1`–`V5` migrations); Hibernate only validates that the entities match it.

### Design decisions

| Decision | Why | Trade-off |
|----------|-----|-----------|
| Modular monolith, not microservices | One database, no network failures or distributed transactions | Boundaries need discipline, so they are tested |
| In-process events, no message broker | Same-transaction guarantee for free | A broker + outbox would be needed if billing became its own service |
| Optimistic locking | Conflicts are rare; no locks held while a user is thinking | The loser reloads and retries |
| Money as a value type | Exact rupees and paise, never `double` | A little more code than raw `BigDecimal` |
| Risk score advisory only | Explainable, and a person stays accountable | Adjusters still review every claim |
| One Docker image serving React | One host, same origin, no CORS | Frontend and backend deploy together |
| Testcontainers PostgreSQL in tests | Locks, constraints and SQL behave as in production | Tests need Docker |

---

## Tech stack

| Layer | Technology |
|-------|------------|
| Backend | Java 21, Spring Boot 4 (Web MVC, Data JPA, Validation, Actuator), Hibernate 7 |
| Database | PostgreSQL 17, Flyway migrations |
| Frontend | React 19, TypeScript, Vite, React Router, plain CSS |
| Tests | JUnit 6, AssertJ, Testcontainers, PIT mutation testing |
| Delivery | Docker (multi-stage, single image), Render (app), Neon (PostgreSQL) |

## Repository layout

```
insurance-platform/
├── backend/                     Spring Boot modular monolith
│   └── src/main/java/com/palak/insurance/
│       ├── shared/              Money, PaymentPlan, BaseEntity, RiskLevel, errors, web config
│       ├── policy/              api · application · domain (+ rating) · events · infrastructure
│       ├── billing/             api · application · domain · infrastructure
│       ├── claims/              api · application · domain (+ risk triage) · infrastructure
│       └── reporting/           api · application (read-only SQL)
│   └── src/main/resources/db/migration/   V1–V5 Flyway migrations
├── frontend/                    React + TypeScript + Vite
│   └── src/  app/ · shared/{api,lib,ui} · features/{dashboard,quotes,policies,billing,claims}
├── db/
│   ├── seed/                    generate-data.sql (1M rows), demo-seed.sql (small, re-runnable)
│   └── benchmarks/              loss-ratio-benchmark.sql
├── docs/                        requirements, domain rules, API, architecture, design
├── Dockerfile                   one image: React built and served by Spring Boot
├── docker-compose.yml           PostgreSQL (+ the app)
└── render.yaml                  deploy blueprint
```

---

## Run it locally

Prerequisites: JDK 21+, Maven 3.9+, Node 20+, Docker Desktop running.

```bash
# 1. database
docker compose up -d db

# 2. backend on http://localhost:8080 (Flyway creates the tables on first start)
cd backend
mvn spring-boot:run

# 3. frontend on http://localhost:5173 (/api calls are forwarded to :8080)
cd frontend
npm install
npm run dev
```

Health check: http://localhost:8080/api/v1/health returns `{"status":"UP"}`.
To run everything as one container instead: `docker compose up --build` (http://localhost:8080).

Sample data (5,000 policies, ~1,500 risk-scored claims; safe to re-run):
```bash
docker compose exec -T db psql -U insurance -d insurance -f /db/seed/demo-seed.sql
```

## Tests

```bash
cd backend
mvn verify                    # all 132 tests; integration tests start PostgreSQL in Docker
mvn test -Dtest='*Test'       # only the fast tests, no Docker needed
```

| Kind | Examples | Needs Docker |
|------|----------|--------------|
| Unit | `PolicyTest`, `ClaimTest`, `ClaimRiskAssessorTest`, `MoneyTest`, `AutoRatingStrategyTest` | no |
| Property-style (seeded random / exhaustive) | `InstallmentPropertiesTest`, `RatingStrategyContract` | no |
| Architecture | `ModuleBoundaryTest` | no |
| Integration | `PolicyLifecycleIT`, `BillingEventsIT`, `IssueRollbackIT`, `ClaimFlowIT`, `ReportingIT` | yes |
| Concurrency | `LostUpdateIT` | yes |

Mutation testing (do the tests catch deliberately broken code?):
```bash
mvn test-compile org.pitest:pitest-maven:mutationCoverage    # report: target/pit-reports/index.html
```

## Reproduce the benchmark

```bash
docker compose up -d db
(cd backend && mvn spring-boot:run)    # start once so Flyway creates the tables, then stop it
docker compose exec -T db psql -U insurance -d insurance -f /db/seed/generate-data.sql
docker compose exec -T db psql -U insurance -d insurance -f /db/benchmarks/loss-ratio-benchmark.sql > benchmark.txt
```
Read the third `Execution Time` of each query, before and after. Run this on your own machine, not on a free hosted database.

## Deployment

The live demo runs as one Docker image on Render's free tier, with PostgreSQL on Neon's free tier.
`render.yaml` defines the service; it needs three environment variables:

| Variable | Example |
|----------|---------|
| `DB_URL` | `jdbc:postgresql://<host>/neondb?sslmode=require` (direct host, not `-pooler`) |
| `DB_USER` / `DB_PASSWORD` | from the Neon connection string |

Health check path: `/api/v1/health`. Every push to `main` redeploys; versions are git tags (`v0.1.0`, …).
Load the demo data on the hosted database with:
```bash
docker run --rm -v "$PWD/db:/db" postgres:17-alpine psql "postgresql://USER:PASSWORD@HOST/neondb?sslmode=require" -f /db/seed/demo-seed.sql
```

## API

All endpoints are under `/api/v1`. The main ones:

| Method | Path | Does |
|--------|------|------|
| POST | `/policies` | submit a draft with the driver's risk details |
| POST | `/policies/{id}/quote` · `/bind` · `/issue` · `/cancel` | price it and move it through the lifecycle |
| PATCH | `/policies/{id}/holder` | rename the holder (rejected if the version is stale) |
| GET | `/policies/{id}/invoices` · POST `/invoices/{id}/pay` | billing |
| POST | `/claims` | report a claim (risk-scored on intake) |
| GET | `/claims/awaiting-decision` | decision queue, riskiest first |
| POST | `/claims/{id}/approve` · `/deny` · `/pay` · `/close` | adjuster actions |
| GET | `/reports/dashboard` · `/reports/loss-ratio?months=6` | KPIs and chart data |

Full request and response shapes: [docs/api-contracts.md](docs/api-contracts.md).
Every business rule and the test that proves it: [docs/domain-rules.md](docs/domain-rules.md).

## Known limitations

- Loss ratio uses annual premium ÷ 12 per month in force, not earned premium by the day.
- `EXPIRED` is a valid state, but no scheduled job moves policies into it yet.
- No sign-in or user roles yet.
- The risk score uses fixed rules, not a model trained on claim outcomes.

## Troubleshooting

- **Integration tests fail to start**: Docker Desktop must be running.
- **`Schema-validation` error on startup**: the local database is from an older version; reset it with `docker compose down -v`.
- **Live demo slow on first load**: the free host is waking up; wait about a minute.
