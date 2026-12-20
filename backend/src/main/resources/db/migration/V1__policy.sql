-- Policy module: one row per auto policy, from submission to cancellation/expiry.
CREATE TABLE policy (
    id                bigserial      PRIMARY KEY,
    version           bigint         NOT NULL DEFAULT 0,
    created_at        timestamptz    NOT NULL DEFAULT now(),

    policy_number     varchar(20)    UNIQUE,
    holder_name       varchar(120)   NOT NULL,
    product           varchar(20)    NOT NULL,
    status            varchar(20)    NOT NULL,
    payment_plan      varchar(20)    NOT NULL,

    -- risk profile used by rating
    driver_age        integer        NOT NULL CHECK (driver_age BETWEEN 18 AND 100),
    vehicle_year      integer        NOT NULL,
    accidents         integer        NOT NULL CHECK (accidents >= 0),

    -- price and its breakdown (set at quote)
    coverage_limit    numeric(12,2)  NOT NULL CHECK (coverage_limit > 0),
    base_rate         numeric(12,2),
    driver_factor     numeric(4,2),
    vehicle_factor    numeric(4,2),
    accident_factor   numeric(4,2),
    annual_premium    numeric(12,2),

    -- cover period (set at issue; cancellation ends cover early)
    effective_date    date,
    expiry_date       date,
    cancellation_date date,

    CONSTRAINT cover_dates_ordered CHECK (expiry_date IS NULL OR expiry_date > effective_date)
);

CREATE INDEX idx_policy_status ON policy (status);
CREATE INDEX idx_policy_created_at ON policy (created_at DESC);
