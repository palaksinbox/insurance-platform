# Cover — Auto Insurance Platform

A property & casualty insurance platform for car insurance: quote a price, issue the policy,
bill the customer, and handle claims. Java 21 + Spring Boot modular monolith, PostgreSQL,
and a separate React + TypeScript frontend.

The focus is correctness you can measure:

| # | Outcome | How it's proven |
|---|---------|-----------------|
| 1 | Report time before → after indexing, on 1M policies / 300K claims | `db/benchmarks/loss-ratio-benchmark.sql` (`EXPLAIN ANALYZE`) |
| 2 | 0 rupee billing discrepancies across 100,000 random premiums × 2 plans | property-style tests (`InstallmentPropertiesTest`) |
| 3 | 0 lost updates with 50 concurrent edits of one policy | `LostUpdateIT` on real PostgreSQL |
| 4 | Mutation score of the domain tests | PIT report |

Record your measured numbers in [docs/metrics-report.md](docs/metrics-report.md).

## What it does

```
POLICY                        BILLING                       CLAIMS
DRAFT → QUOTED → BOUND → ISSUED ──PolicyIssued──▶ 1 or 12 invoices
  rating engine prices risk     (same transaction,          REPORTED → APPROVED → PAID → CLOSED
                                 idempotent)                         ↘ DENIED ──────────▶ CLOSED
ISSUED → CANCELLED (cover ends on the cancellation date; earlier losses stay covered)
REPORTING: loss ratio, premium written, open claims, quote-to-bind (read-only SQL)
```

## Repository layout

```
insurance-platform/
├── backend/            Spring Boot modular monolith
│   └── src/main/java/com/palak/insurance/
│       ├── shared/     Money, PaymentPlan, BaseEntity, errors, web config
│       ├── policy/     api · application · domain (+ rating) · events · infrastructure
│       ├── billing/    api · application · domain · infrastructure
│       ├── claims/     api · application · domain · infrastructure
│       └── reporting/  api · application (read-only SQL)
├── frontend/           React + TypeScript + Vite
│   └── src/  app/ · shared/{api,lib,ui} · features/{dashboard,quotes,policies,billing,claims}
├── db/                 seed data generator, index benchmark
├── docs/               requirements, domain rules, API, architecture, design, metrics
├── Dockerfile          one image: React built and served by Spring Boot
└── docker-compose.yml  PostgreSQL (+ the app)
```

## Prerequisites

- JDK 21 or newer (`java -version`)
- Maven 3.9+ (`mvn -v`)
- Node 20+ (`node -v`)
- Docker Desktop, running (for PostgreSQL and the integration tests)

## Run it locally (development)

```bash
# 1. database
docker compose up -d db

# 2. backend on http://localhost:8080 (Flyway creates the tables on first start)
cd backend
mvn spring-boot:run

# 3. frontend on http://localhost:5173 (calls to /api are forwarded to :8080)
cd frontend
npm install
npm run dev
```

Check the backend: http://localhost:8080/api/v1/health returns `{"status":"UP"}`.

## Run it as one container

```bash
docker compose up --build        # app + database on http://localhost:8080
```

## Tests

```bash
cd backend
mvn verify          # unit + property tests, plus integration tests on PostgreSQL (needs Docker)
mvn test -Dtest='*Test'   # only the fast unit/property tests, no Docker needed
```

| Kind | Examples | Needs Docker |
|------|----------|--------------|
| Unit | `PolicyTest`, `ClaimTest`, `CoverPeriodTest`, `MoneyTest`, `AutoRatingStrategyTest` | no |
| Property-style (seeded random / exhaustive) | `InstallmentPropertiesTest`, `RatingStrategyContract` | no |
| Architecture | `ModuleBoundaryTest` (modules only use each other's `application`/`events`) | no |
| Integration | `PolicyLifecycleIT`, `BillingEventsIT`, `IssueRollbackIT`, `ClaimFlowIT`, `ReportingIT` | yes |
| Concurrency | `LostUpdateIT` | yes |

### Mutation testing

```bash
cd backend
mvn test-compile org.pitest:pitest-maven:mutationCoverage
# open target/pit-reports/index.html
```

## Benchmark the reporting indexes

```bash
docker compose up -d db
(cd backend && mvn spring-boot:run)      # start once so Flyway creates the tables, then stop it
docker compose exec -T db psql -U insurance -d insurance -f /db/seed/generate-data.sql
docker compose exec -T db psql -U insurance -d insurance -f /db/benchmarks/loss-ratio-benchmark.sql > benchmark.txt
```

Use the third run's `Execution Time` of each query, before and after, in `docs/metrics-report.md`.
Run benchmarks on your own machine, never on a free hosted database.

## Deploy

One Docker image (see `Dockerfile`) on any container host, plus a managed PostgreSQL.
Set `DB_URL`, `DB_USER`, `DB_PASSWORD` (and `PORT` if the host requires it).
Health check path: `/api/v1/health`.

Deploy checkpoints and rollback rules are in [PROJECT_STATE.md](PROJECT_STATE.md) §6b.
For a public demo, seed a small dataset:
`psql "<your-db-url>" -v policies=5000 -v claims=1500 -f db/seed/generate-data.sql`.

## Troubleshooting

- **Parent POM not found**: set `spring-boot-starter-parent` in `backend/pom.xml` to the latest 4.x version shown on start.spring.io.
- **Integration tests fail to start**: Docker Desktop must be running.
- **`Schema-validation` error on startup**: the database was created by an older version; run `docker compose down -v` to reset the local database.
