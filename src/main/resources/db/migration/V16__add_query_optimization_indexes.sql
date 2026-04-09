-- V16: Query optimization indexes based on SQL analysis
-- Cross-referenced every JDBC repository query against existing indexes

-- CRITICAL: Merchant order queries JOIN on batches.store_id (no index exists)
CREATE INDEX IF NOT EXISTS idx_surprise_bag_batches_store_id ON surprise_bag_batches(store_id);

-- CRITICAL: Discovery page filtering by category and city
CREATE INDEX IF NOT EXISTS idx_stores_category ON stores(UPPER(category));
CREATE INDEX IF NOT EXISTS idx_stores_city ON stores(UPPER(city));

-- HIGH: Customer order history — ORDER BY created_at DESC causes external sort
CREATE INDEX IF NOT EXISTS idx_orders_customer_status_created
    ON orders(customer_user_id, status, created_at DESC);

-- HIGH: Double-reserve check — composite filter on 3 columns
CREATE INDEX IF NOT EXISTS idx_orders_customer_batch_status
    ON orders(customer_user_id, batch_id, status);

-- HIGH: Audit log retrieval — ORDER BY created_at DESC, id DESC
CREATE INDEX IF NOT EXISTS idx_audit_logs_created_id
    ON audit_logs(created_at DESC, id DESC);

-- MEDIUM: Consent listing — ORDER BY granted_at DESC, id DESC
CREATE INDEX IF NOT EXISTS idx_consents_user_granted
    ON consents(user_id, granted_at DESC, id DESC);

-- MEDIUM: No-show detection — composite for event type filtering
CREATE INDEX IF NOT EXISTS idx_order_events_status_reason_created
    ON order_events(to_status, reason, created_at);
