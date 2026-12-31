-- When you were emailed about this signup. Empty means not yet, so an alert that fails is tried again and never lost.
ALTER TABLE business_subscriptions ADD COLUMN signup_alerted_at TIMESTAMPTZ;
