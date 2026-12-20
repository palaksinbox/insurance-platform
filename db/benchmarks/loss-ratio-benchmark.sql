-- Outcome metric #1: report time before and after indexing.
-- Needs the seeded data (db/seed/generate-data.sql). Run on your machine, not on a free hosted database.
--
--   docker compose exec -T db psql -U insurance -d insurance -f /db/benchmarks/loss-ratio-benchmark.sql > benchmark.txt
--
-- Each query runs 3 times; use the "Execution Time" of the 3rd run (warm cache) in the README results table.
-- Also note the plan line: "Seq Scan" before, "Index Only Scan" / "Index Scan" after.

\echo ''
\echo '################ BEFORE: reporting indexes removed ################'
DROP INDEX IF EXISTS idx_claim_status_loss_date;
DROP INDEX IF EXISTS idx_claim_policy;
ANALYZE claim;

\echo '--- Q1: claims paid this month (dashboard loss ratio, selective) ---'
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';

\echo '--- Q2: claims paid per month, last 12 months (wide range) ---'
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;

\echo '--- Q3: all claims of one policy (policy detail page) ---'
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);

\echo ''
\echo '################ AFTER: indexes from V4__indexes.sql recreated ################'
CREATE INDEX idx_claim_status_loss_date ON claim (status, loss_date) INCLUDE (approved_amount);
CREATE INDEX idx_claim_policy ON claim (policy_id);
VACUUM (ANALYZE) claim;

\echo '--- Q1 ---'
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';
EXPLAIN (ANALYZE, BUFFERS)
SELECT COALESCE(SUM(approved_amount), 0)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) AND loss_date < date_trunc('month', current_date) + interval '1 month';

\echo '--- Q2 ---'
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;
EXPLAIN (ANALYZE, BUFFERS)
SELECT date_trunc('month', loss_date) AS month, SUM(approved_amount)
  FROM claim
 WHERE status IN ('PAID', 'CLOSED') AND approved_amount IS NOT NULL
   AND loss_date >= date_trunc('month', current_date) - interval '11 months'
 GROUP BY 1 ORDER BY 1;

\echo '--- Q3 ---'
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM claim WHERE policy_id = (SELECT min(id) + 12345 FROM policy);
