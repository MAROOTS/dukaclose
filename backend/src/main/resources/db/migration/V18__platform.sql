-- The platform layer: plans, each client's subscription, payments you record, and who may run the platform.

CREATE TABLE plans (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    code                VARCHAR(20) NOT NULL UNIQUE,
    name                VARCHAR(60) NOT NULL,
    max_shops           INTEGER,                          -- NULL means unlimited
    monthly_price_minor BIGINT,                           -- NULL until the owner of the platform sets a price
    active              BOOLEAN     NOT NULL DEFAULT TRUE,
    sort_order          INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT ck_plans_max_shops CHECK (max_shops IS NULL OR max_shops >= 1),
    CONSTRAINT ck_plans_price     CHECK (monthly_price_minor IS NULL OR monthly_price_minor >= 0)
);
INSERT INTO plans (code, name, max_shops, sort_order) VALUES
    ('STARTER',  'Starter',  1,    1),
    ('GROWTH',   'Growth',   3,    2),
    ('BUSINESS', 'Business', NULL, 3);

CREATE TABLE platform_settings (
    key        VARCHAR(40)  PRIMARY KEY,
    value      VARCHAR(100) NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
INSERT INTO platform_settings (key, value) VALUES
    ('trial_days', '14'),
    ('grace_days', '7'),
    ('require_approval', 'true');

CREATE TABLE business_subscriptions (
    business_id    UUID         PRIMARY KEY REFERENCES businesses (id),
    plan_id        UUID         NOT NULL REFERENCES plans (id),
    state_override VARCHAR(12),                           -- set by a person; the rest is worked out from the dates
    billing_exempt BOOLEAN      NOT NULL DEFAULT FALSE,   -- your own shops and friends: never billed
    signup_source  VARCHAR(10)  NOT NULL DEFAULT 'ADMIN',
    trial_ends_on  DATE,
    paid_until     DATE,
    approved_at    TIMESTAMPTZ,
    notes          VARCHAR(500),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_bs_override CHECK (state_override IS NULL OR state_override IN ('PENDING', 'SUSPENDED', 'CANCELLED')),
    CONSTRAINT ck_bs_source   CHECK (signup_source IN ('ADMIN', 'SELF', 'LEGACY'))
);

-- Every business that exists today keeps working exactly as it does now: unlimited and never billed
INSERT INTO business_subscriptions (business_id, plan_id, billing_exempt, signup_source)
SELECT b.id, (SELECT id FROM plans WHERE code = 'BUSINESS'), TRUE, 'LEGACY' FROM businesses b;

-- A business can never exist without a subscription: a new one starts on a trial of the default length.
-- Signup and the admin console then adjust that row (pending approval, a different plan, and so on).
CREATE FUNCTION create_default_subscription() RETURNS trigger AS $$
DECLARE
    v_days INTEGER;
BEGIN
    SELECT COALESCE((SELECT value::integer FROM platform_settings WHERE key = 'trial_days'), 14) INTO v_days;
    INSERT INTO business_subscriptions (business_id, plan_id, trial_ends_on)
    VALUES (NEW.id, (SELECT id FROM plans WHERE code = 'STARTER'), CURRENT_DATE + v_days);
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_businesses_subscription AFTER INSERT ON businesses
    FOR EACH ROW EXECUTE FUNCTION create_default_subscription();

CREATE TABLE subscription_payments (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id  UUID         NOT NULL REFERENCES businesses (id),
    amount_minor BIGINT       NOT NULL,
    method       VARCHAR(10)  NOT NULL,
    reference    VARCHAR(40),
    period_from  DATE         NOT NULL,
    period_to    DATE         NOT NULL,
    note         VARCHAR(200),
    recorded_by  UUID         NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_sp_amount    CHECK (amount_minor > 0),
    CONSTRAINT ck_sp_method    CHECK (method IN ('MPESA', 'CASH', 'BANK', 'OTHER')),
    CONSTRAINT ck_sp_period    CHECK (period_to >= period_from),
    -- an M-Pesa payment is only real with its transaction code
    CONSTRAINT ck_sp_reference CHECK (method <> 'MPESA' OR char_length(btrim(COALESCE(reference, ''))) >= 8)
);
-- one M-Pesa code can pay for one period only, however it is spelt
CREATE UNIQUE INDEX uq_sp_mpesa_reference ON subscription_payments (upper(btrim(reference))) WHERE method = 'MPESA';
CREATE INDEX ix_sp_business ON subscription_payments (business_id, created_at DESC);
CREATE TRIGGER trg_subscription_payments_append_only BEFORE UPDATE OR DELETE ON subscription_payments
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();

CREATE TABLE platform_admins (
    user_id    UUID        PRIMARY KEY REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE platform_events (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    seq         BIGINT      GENERATED ALWAYS AS IDENTITY,
    actor_id    UUID        NOT NULL REFERENCES users (id),
    business_id UUID        REFERENCES businesses (id),
    kind        VARCHAR(30) NOT NULL,
    details     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_pe_kind CHECK (kind IN ('CLIENT_CREATED', 'CLIENT_APPROVED', 'PLAN_CHANGED', 'TRIAL_EXTENDED',
        'PAYMENT_RECORDED', 'CLIENT_SUSPENDED', 'CLIENT_REACTIVATED', 'CLIENT_CANCELLED', 'OWNER_PASSWORD_RESET',
        'SETTING_CHANGED', 'PLAN_EDITED', 'NOTE_CHANGED')),
    CONSTRAINT ck_pe_details CHECK (jsonb_typeof(details) = 'object')
);
CREATE INDEX ix_pe_business ON platform_events (business_id, created_at DESC);
CREATE TRIGGER trg_platform_events_append_only BEFORE UPDATE OR DELETE ON platform_events
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();
