# Architecture

A **modular monolith**: one Spring Boot application split into modules with hard boundaries,
and a separate React frontend that talks to it only through a versioned REST API (`/api/v1`).

```mermaid
flowchart LR
  subgraph FE[frontend/ React + TS]
    P[pages] --> H[useAsync hooks] --> C[features/*/api] --> HC[shared/api/httpClient]
  end
  HC -- REST /api/v1 --> CTRL
  subgraph BE[backend/ Spring Boot]
    CTRL[api: controllers + DTOs] --> APP[application: services]
    APP --> DOM[domain: entities, state machines, rules]
    APP --> INF[infrastructure: repositories]
  end
  INF --> DB[(PostgreSQL)]
```

## Modules

| Module | Owns | Public to other modules |
|--------|------|-------------------------|
| `policy` | `policy` table, lifecycle, rating | `PolicyService` (incl. `coverageOn`), `PolicyIssued` event |
| `billing` | `invoice` table | `BillingService` |
| `claims` | `claim` table | `ClaimService` |
| `reporting` | nothing (read-only) | `ReportingService` |
| `shared` | `Money`, `PaymentPlan`, `BaseEntity`, errors | everything |

Rules, enforced by `ModuleBoundaryTest`:
1. A module uses another only through its `application` or `events` packages.
2. `domain` never imports web, repository or application code.
3. `shared` depends on no business module.
4. No module reads another's tables. The one exception is `reporting`, which runs read-only SQL across tables because reports are aggregations.

## Layers inside a module

| Layer | Responsibility | Example |
|-------|----------------|---------|
| `api` | HTTP only: validate input, map to commands, map entities to DTOs | `PolicyController`, `PolicyMapper` |
| `application` | Use cases: load → call domain → save → publish | `PolicyService.issue` |
| `domain` | Business rules and state | `Policy.issue`, `Claim.approve`, `AutoRatingStrategy` |
| `infrastructure` | Persistence | `PolicyRepository` |

## Key flows

**Issue a policy.** `PolicyService.issue` → `Policy.issue()` (state machine check, cover dates, number) →
publishes `PolicyIssued` → `BillingService.onPolicyIssued` creates invoices **in the same transaction**.
If billing fails, the issue rolls back (`IssueRollbackIT`). A repeated event creates nothing
(existence check + unique `(policy_id, installment_no)`; `BillingEventsIT`).

**Report a claim.** `ClaimService.report` asks `PolicyService.coverageOn(policyId, lossDate)`.
Cover is judged **on the date of loss**: a policy cancelled later still covers earlier losses.

**Concurrent edits.** Every entity has a `@Version`. Edits carry the version the user loaded;
a stale copy is rejected by the domain check or by the database's optimistic lock at commit (`LostUpdateIT`).

## Design decisions

| Decision | Why | Trade-off |
|----------|-----|-----------|
| Modular monolith, not microservices | One team, one database; no network failures or distributed transactions to manage | Must keep boundaries disciplined (tested) |
| In-process events, no broker | Same-transaction guarantees for free | Not durable across processes; a broker + outbox would be needed if billing became a separate service |
| Flyway owns the schema; Hibernate only validates | Versioned, reviewable database changes | Every change needs a migration |
| Optimistic locking | Conflicts are rare; no locks held while users think | The loser must reload and retry |
| Strategy pattern for rating | New product = new class; no `if/else` on product | One more indirection |
| Money as an immutable value type | Exact rupees and paise, no `double` errors | Slightly more code than raw `BigDecimal` |
| One Docker image serving React | One host, same origin, no CORS | Frontend and backend deploy together |
| Testcontainers PostgreSQL in tests | Locking, constraints and SQL behave exactly as in production | Tests need Docker |

## Known simplifications

- Loss ratio uses premium ÷ 12 per month in force, not exact earned premium by days.
- `EXPIRED` is a valid state but no scheduled job moves policies into it yet.
- No authentication in v1.
