-- Claims module: a loss reported against a policy.
CREATE TABLE claim (
    id               bigserial      PRIMARY KEY,
    version          bigint         NOT NULL DEFAULT 0,
    created_at       timestamptz    NOT NULL DEFAULT now(),

    claim_number     varchar(20)    UNIQUE,
    policy_id        bigint         NOT NULL,
    policy_number    varchar(20),            -- snapshot for display; claims never joins the policy table
    loss_date        date           NOT NULL,
    reported_on      date           NOT NULL,
    description      varchar(500)   NOT NULL,
    claimed_amount   numeric(12,2)  NOT NULL CHECK (claimed_amount > 0),
    approved_amount  numeric(12,2),
    status           varchar(20)    NOT NULL,

    CONSTRAINT approved_not_above_claimed CHECK (approved_amount IS NULL OR approved_amount <= claimed_amount)
);
