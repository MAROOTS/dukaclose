-- Self-signup at close.digiduka.co.ke/signup.

-- Each signup made from an address. Read to limit how many one address can make in a day, kept two days, then purged.
CREATE TABLE signup_attempts (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ip         VARCHAR(45) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_signup_attempts_ip ON signup_attempts (ip, created_at DESC);

-- Two new kinds in the platform history: a client signing up, and you turning a signup down.
ALTER TABLE platform_events DROP CONSTRAINT ck_pe_kind;
ALTER TABLE platform_events ADD CONSTRAINT ck_pe_kind CHECK (kind IN ('CLIENT_CREATED', 'CLIENT_APPROVED',
    'PLAN_CHANGED', 'TRIAL_EXTENDED', 'PAYMENT_RECORDED', 'CLIENT_SUSPENDED', 'CLIENT_REACTIVATED', 'CLIENT_CANCELLED',
    'OWNER_PASSWORD_RESET', 'SETTING_CHANGED', 'PLAN_EDITED', 'NOTE_CHANGED', 'CLIENT_SIGNED_UP', 'CLIENT_DECLINED'));
