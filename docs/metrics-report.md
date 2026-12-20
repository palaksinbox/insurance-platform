# Metrics report

Fill in **only numbers you measured** on your own machine. Note the machine (CPU, RAM) once.

Machine: `[CPU / RAM / OS]` · Date measured: `[date]`

## 1. Reporting query time before → after indexing

Data: `[N]` policies, `[N]` claims (`db/seed/generate-data.sql`).
Source: `benchmark.txt` from `db/benchmarks/loss-ratio-benchmark.sql`, third (warm) run of each query.

| Query | Before (plan, time) | After (plan, time) | Speed-up |
|-------|---------------------|--------------------|----------|
| Q1 claims paid this month | `[Seq Scan, __ ms]` | `[Index Only Scan, __ ms]` | `[__x]` |
| Q2 claims paid per month, 12 months | `[__]` | `[__]` | `[__x]` |
| Q3 claims of one policy | `[__]` | `[__]` | `[__x]` |

What it shows: `[e.g. the selective monthly query benefits most; the 12-month query reads a large share of the table, so the gain is smaller]`

## 2. Billing correctness

`InstallmentPropertiesTest`: 100,000 random premiums × 2 plans (the test prints the count), discrepancies found: `[0]`.

## 3. Concurrent edits

`LostUpdateIT`: 50 simultaneous edits of one policy → saved `[1]`, rejected `[49]`, lost `[0]`.

## 4. Test quality

| Measure | Value | Source |
|---------|-------|--------|
| Tests | `[N]` unit/property + `[N]` integration | `mvn verify` summary |
| Mutation score | `[__%]` (`[killed]/[total]` mutants) | `target/pit-reports/index.html` |
| Line coverage of mutated classes | `[__%]` | same report |

## Resume lines (fill from the tables above)

- Reduced monthly loss-ratio report time on `[1M]` policies / `[300K]` claims from `[__ ms]` to `[__ ms]` with a covering index, verified with `EXPLAIN ANALYZE`.
- Guaranteed `0` billing discrepancies across `[N]` property-generated premiums and `0` lost updates under 50 concurrent edits.
- Reached a `[__%]` PIT mutation score on the domain layer.
