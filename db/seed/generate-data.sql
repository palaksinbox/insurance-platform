-- Synthetic data for demos and benchmarks.
-- Run AFTER the app has started once (Flyway creates the tables).
--
--   Benchmark size (default, 1M policies / 300K claims):
--     docker compose exec -T db psql -U insurance -d insurance -f /db/seed/generate-data.sql
--   Demo size for a hosted database:
--     psql "$DATABASE_URL" -v policies=5000 -v claims=1500 -f db/seed/generate-data.sql
--
-- Synthetic rows use numbers POL-1xxxxxxxx / CLM-1xxxxxxxx so they never clash with app-created ones.

\if :{?policies} \else \set policies 1000000 \endif
\if :{?claims}   \else \set claims 300000    \endif
\timing on

-- 1) Policies: risk details random, premium priced with the same rules as AutoRatingStrategy,
--    cover starting at random over the last two years.
INSERT INTO policy (version, created_at, policy_number, holder_name, product, status, payment_plan,
                    driver_age, vehicle_year, accidents, coverage_limit,
                    base_rate, driver_factor, vehicle_factor, accident_factor, annual_premium,
                    effective_date, expiry_date, cancellation_date)
SELECT 0,
       s.eff::timestamptz,
       'POL-' || (100000000 + s.g),
       'Customer ' || s.g,
       'AUTO',
       CASE WHEN s.r < 0.08 THEN 'CANCELLED'
            WHEN s.eff + 365 <= current_date THEN 'EXPIRED'
            ELSE 'ISSUED' END,
       CASE WHEN random() < 0.6 THEN 'MONTHLY' ELSE 'ANNUAL' END,
       s.age, s.vy, s.acc,
       (ARRAY[200000, 300000, 500000])[1 + floor(random() * 3)::int],
       12000, f.df, f.vf, f.af,
       round(12000 * f.df * f.vf * f.af, 2),
       s.eff,
       s.eff + 365,
       CASE WHEN s.r < 0.08
            THEN s.eff + floor(random() * (LEAST(current_date, s.eff + 364) - s.eff + 1))::int END
  FROM (SELECT g,
               18 + floor(random() * 63)::int                         AS age,
               2008 + floor(random() * 19)::int                       AS vy,
               (ARRAY[0, 0, 0, 0, 1, 1, 2, 3])[1 + floor(random() * 8)::int] AS acc,
               current_date - floor(random() * 730)::int              AS eff,
               random()                                               AS r
          FROM generate_series(1, :policies) AS g) s
 CROSS JOIN LATERAL (
       SELECT CASE WHEN s.age < 25 THEN 1.50 WHEN s.age > 60 THEN 1.20 ELSE 1.00 END            AS df,
              CASE WHEN extract(year FROM current_date)::int - s.vy > 10 THEN 1.15 ELSE 1.00 END AS vf,
              1 + 0.25 * s.acc                                                                  AS af) f;

-- 2) Claims: each on a random synthetic policy, with a loss date inside that policy's cover and not in the future.
WITH bounds AS (
    SELECT min(id) AS min_id, count(*) AS n FROM policy WHERE policy_number LIKE 'POL-1%'
), picks AS (
    SELECT g, b.min_id + floor(random() * b.n)::bigint AS pid, random() AS r1, random() AS r2, random() AS r3
      FROM generate_series(1, :claims) AS g CROSS JOIN bounds b
)
INSERT INTO claim (version, created_at, claim_number, policy_id, policy_number, loss_date, reported_on,
                   description, claimed_amount, approved_amount, status)
SELECT 0, now(),
       'CLM-' || (100000000 + k.g),
       p.id, p.policy_number,
       d.loss_date,
       LEAST(current_date, d.loss_date + floor(random() * 10)::int),
       'Synthetic claim',
       c.claimed,
       CASE WHEN st.status IN ('APPROVED', 'PAID', 'CLOSED')
            THEN round((c.claimed * (0.5 + random() * 0.5))::numeric, 2) END,
       st.status
  FROM picks k
  JOIN policy p ON p.id = k.pid
 CROSS JOIN LATERAL (
       SELECT LEAST(current_date, LEAST(p.expiry_date, COALESCE(p.cancellation_date, p.expiry_date)) - 1) AS last_day) l
 CROSS JOIN LATERAL (
       SELECT p.effective_date + floor(k.r1 * (l.last_day - p.effective_date + 1))::int AS loss_date) d
 CROSS JOIN LATERAL (
       -- skewed: most claims small, a few large (uses k.r3 so each row gets its own amount)
       SELECT round((1000 + 110000 * power(k.r3, 2.5))::numeric, 2) AS claimed) c
 CROSS JOIN LATERAL (
       SELECT CASE WHEN k.r2 < 0.10 THEN 'REPORTED'
                   WHEN k.r2 < 0.15 THEN 'APPROVED'
                   WHEN k.r2 < 0.25 THEN 'DENIED'
                   WHEN k.r2 < 0.55 THEN 'PAID'
                   ELSE 'CLOSED' END AS status) st
 WHERE l.last_day >= p.effective_date;

-- 3) Refresh statistics and the visibility map (needed for index-only scans).
VACUUM (ANALYZE) policy;
VACUUM (ANALYZE) claim;

SELECT (SELECT count(*) FROM policy) AS policies, (SELECT count(*) FROM claim) AS claims;
