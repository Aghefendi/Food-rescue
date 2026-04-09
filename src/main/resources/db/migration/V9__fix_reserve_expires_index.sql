-- =============================================
-- V9: Fix partial index on orders.reserve_expires_at
-- V5 used WHERE status = 'RESERVED' but code uses PAYMENT_PENDING
-- =============================================

DROP INDEX IF EXISTS idx_orders_reserve_expires_at;

CREATE INDEX idx_orders_reserve_expires_at ON orders(reserve_expires_at)
    WHERE status = 'PAYMENT_PENDING' AND reserve_expires_at IS NOT NULL;
