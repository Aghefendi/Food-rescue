CREATE TABLE IF NOT EXISTS order_reserve_requests (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    customer_user_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    order_id BIGINT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_order_reserve_requests_status
    ON order_reserve_requests(status);
