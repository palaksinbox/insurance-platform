-- Claims triage: risk assessed once at first notice of loss and stored with the claim
-- (a snapshot of what the adjuster saw, not recalculated later).
ALTER TABLE claim ADD COLUMN risk_score   integer CHECK (risk_score BETWEEN 0 AND 100);
ALTER TABLE claim ADD COLUMN risk_level   varchar(10);
ALTER TABLE claim ADD COLUMN risk_reasons varchar(1000);
