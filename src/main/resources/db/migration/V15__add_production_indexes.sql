-- merchant_members: user_id lookups for auth checks
CREATE INDEX IF NOT EXISTS idx_merchant_members_user_id ON merchant_members(user_id);

-- merchant_members: store + role composite for role-based queries
CREATE INDEX IF NOT EXISTS idx_merchant_members_store_role ON merchant_members(store_id, role);

-- device_tokens: partial index for active tokens used in notification dispatch
CREATE INDEX IF NOT EXISTS idx_device_tokens_user_active ON device_tokens(user_id) WHERE is_active = true;

-- surprise_bag_batches: pickup_end_at for no-show worker scans
CREATE INDEX IF NOT EXISTS idx_bag_batches_pickup_end ON surprise_bag_batches(pickup_end_at);

-- payment_attempts: finalized_at for webhook audit sorting
CREATE INDEX IF NOT EXISTS idx_payment_attempts_finalized ON payment_attempts(finalized_at);
