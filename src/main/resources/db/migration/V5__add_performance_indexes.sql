-- =============================================
-- V5: Performance indexes for common query patterns
-- =============================================

-- orders: customer order history, batch filtering, status transitions, reserve expiry
CREATE INDEX IF NOT EXISTS idx_orders_customer_user_id ON orders(customer_user_id);
CREATE INDEX IF NOT EXISTS idx_orders_batch_id ON orders(batch_id);
CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status);
CREATE INDEX IF NOT EXISTS idx_orders_reserve_expires_at ON orders(reserve_expires_at)
    WHERE status = 'RESERVED' AND reserve_expires_at IS NOT NULL;

-- order_events: audit trail lookups by order
CREATE INDEX IF NOT EXISTS idx_order_events_order_id ON order_events(order_id);

-- payment_attempts: payment lookups by order and status filtering
CREATE INDEX IF NOT EXISTS idx_payment_attempts_order_id ON payment_attempts(order_id);
CREATE INDEX IF NOT EXISTS idx_payment_attempts_status ON payment_attempts(status);

-- notification_jobs: async worker polling by status and schedule
CREATE INDEX IF NOT EXISTS idx_notification_jobs_status_scheduled ON notification_jobs(status, scheduled_at);

-- device_tokens: push notification lookups by user
CREATE INDEX IF NOT EXISTS idx_device_tokens_user_id ON device_tokens(user_id);

-- audit_logs: compliance queries by actor, action, and time
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor_user_id ON audit_logs(actor_user_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_action_created ON audit_logs(action, created_at DESC);

-- stores: discovery queries filter by merchant_status
CREATE INDEX IF NOT EXISTS idx_stores_merchant_status ON stores(merchant_status);
