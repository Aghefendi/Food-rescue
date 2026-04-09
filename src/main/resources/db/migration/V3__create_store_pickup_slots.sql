CREATE TABLE IF NOT EXISTS store_pickup_slots (
    id BIGSERIAL PRIMARY KEY,
    store_id BIGINT NOT NULL REFERENCES stores(id) ON DELETE CASCADE,
    day_of_week VARCHAR(16) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_store_pickup_slot_time CHECK (start_time < end_time)
);

CREATE INDEX IF NOT EXISTS idx_store_pickup_slots_store_day
    ON store_pickup_slots(store_id, day_of_week, start_time);
