ALTER TABLE users ADD COLUMN must_change_password BOOLEAN     NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN session_version      INTEGER     NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN password_changed_at  TIMESTAMPTZ;

-- Failed sign-ins, for lockout. Operational data, not records: old rows are purged.
CREATE TABLE login_failures (
                                id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                identifier VARCHAR(40) NOT NULL,
                                ip         VARCHAR(45) NOT NULL,
                                created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_lf_identifier ON login_failures (identifier, created_at DESC);
CREATE INDEX ix_lf_ip ON login_failures (ip, created_at DESC);

-- The change log learns four security actions
ALTER TABLE change_events DROP CONSTRAINT ck_ce_kind;
ALTER TABLE change_events ADD CONSTRAINT ck_ce_kind CHECK (kind IN (
                                                                    'CREDIT_LIMIT_CHANGED', 'ITEM_CREATED', 'ITEM_UPDATED', 'ITEM_ARCHIVED', 'ITEM_RESTORED', 'PRICE_CHANGED',
                                                                    'REORDER_LEVEL_CHANGED', 'SHOP_CREATED', 'CASHIER_CREATED', 'CASHIER_ASSIGNED', 'CASHIER_UNASSIGNED',
                                                                    'PASSWORD_CHANGED', 'CASHIER_PASSWORD_RESET', 'CASHIER_DEACTIVATED', 'CASHIER_REACTIVATED'));