-- Lookups by policy (Postgres does not index reference columns automatically).
CREATE INDEX idx_invoice_policy ON invoice (policy_id);
CREATE INDEX idx_claim_policy   ON claim (policy_id);

-- Reporting: loss ratio filters paid claims by loss date and sums the approved amount.
-- Covering index so the report can be answered from the index alone.
-- db/benchmarks/loss-ratio-benchmark.sql drops and recreates this to measure the difference.
CREATE INDEX idx_claim_status_loss_date ON claim (status, loss_date) INCLUDE (approved_amount);

-- Reporting: premium earned per month needs policies by cover dates.
CREATE INDEX idx_policy_cover ON policy (effective_date, expiry_date) INCLUDE (annual_premium, cancellation_date, status);
