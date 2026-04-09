-- V17: SQL Pro targeted query-tuning indexes
-- Goal: reduce sort/seq-scan pressure on high-frequency read paths.

-- Merchant analytics and listing queries filter/join on batch_id and created_at range/order.
CREATE INDEX IF NOT EXISTS idx_orders_batch_created_at
    ON orders(batch_id, created_at DESC);

-- Webhook/audit listing query orders by COALESCE(finalized_at, created_at), id.
CREATE INDEX IF NOT EXISTS idx_payment_attempts_finalized_or_created
    ON payment_attempts ((COALESCE(finalized_at, created_at)) DESC, id DESC);

-- Fast existence checks for active order deduplication on reserve endpoint.
CREATE INDEX IF NOT EXISTS idx_orders_customer_batch_active
    ON orders(customer_user_id, batch_id)
    WHERE status IN ('PAYMENT_PENDING', 'PAID_RESERVED');
