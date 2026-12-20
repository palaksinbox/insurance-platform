-- Gives synthetic claims the same intake risk score the app gives new claims
-- (same four signals and bands as ClaimRiskAssessor). App-created claims are left alone.
-- "Earlier claims" = synthetic claims on the same policy with a lower id.

WITH s AS (
    SELECT c.id,
           c.loss_date - p.effective_date                                   AS d,
           round(c.claimed_amount * 100 / p.coverage_limit)::int            AS pct,
           c.claimed_amount * 100 >= p.coverage_limit * 50                  AS big,
           c.claimed_amount * 100 >= p.coverage_limit * 20                  AS mid,
           c.reported_on - c.loss_date                                      AS delay,
           row_number() OVER (PARTITION BY c.policy_id ORDER BY c.id) - 1   AS prior
      FROM claim c
      JOIN policy p ON p.id = c.policy_id
     WHERE c.claim_number LIKE 'CLM-1%' AND c.risk_score IS NULL
), f AS (
    SELECT id,
           LEAST(100,
                 CASE WHEN d < 30 THEN 30 WHEN d < 90 THEN 15 ELSE 0 END
               + CASE WHEN big THEN 30 WHEN mid THEN 15 ELSE 0 END
               + CASE WHEN delay > 30 THEN 20 WHEN delay > 7 THEN 10 ELSE 0 END
               + CASE WHEN prior >= 2 THEN 20 WHEN prior = 1 THEN 10 ELSE 0 END) AS score,
           array_to_string(array_remove(ARRAY[
                 CASE WHEN d < 30 THEN 'Loss within 30 days of cover starting (day ' || d || ') ::+30'
                      WHEN d < 90 THEN 'Loss within 90 days of cover starting (day ' || d || ') ::+15' END,
                 CASE WHEN big THEN 'Claim is ' || pct || '% of the coverage limit ::+30'
                      WHEN mid THEN 'Claim is ' || pct || '% of the coverage limit ::+15' END,
                 CASE WHEN delay > 30 THEN 'Reported ' || delay || ' days after the loss ::+20'
                      WHEN delay > 7  THEN 'Reported ' || delay || ' days after the loss ::+10' END,
                 CASE WHEN prior >= 2 THEN prior || ' earlier claims on this policy ::+20'
                      WHEN prior = 1  THEN '1 earlier claim on this policy ::+10' END
           ], NULL), E'\n') AS reasons
      FROM s
)
UPDATE claim c
   SET risk_score   = f.score,
       risk_level   = CASE WHEN f.score < 30 THEN 'LOW' WHEN f.score < 60 THEN 'MEDIUM' ELSE 'HIGH' END,
       risk_reasons = f.reasons
  FROM f
 WHERE c.id = f.id;

SELECT risk_level, count(*) FROM claim WHERE claim_number LIKE 'CLM-1%' GROUP BY 1 ORDER BY 1;
