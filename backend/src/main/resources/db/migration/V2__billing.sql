-- Billing module: installments for an issued policy.
-- policy_id is a plain reference (no FK into another module's table): modules own their own tables.
CREATE TABLE invoice (
    id              bigserial      PRIMARY KEY,
    version         bigint         NOT NULL DEFAULT 0,
    created_at      timestamptz    NOT NULL DEFAULT now(),

    policy_id       bigint         NOT NULL,
    installment_no  integer        NOT NULL CHECK (installment_no >= 1),
    amount          numeric(12,2)  NOT NULL CHECK (amount >= 0),
    due_date        date           NOT NULL,
    status          varchar(20)    NOT NULL,
    paid_on         date,

    -- idempotency: a repeated PolicyIssued event can never create a second set of invoices
    CONSTRAINT uq_invoice_policy_installment UNIQUE (policy_id, installment_no)
);
