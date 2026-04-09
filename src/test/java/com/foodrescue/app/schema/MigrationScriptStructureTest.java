package com.foodrescue.app.schema;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class MigrationScriptStructureTest {

    @Test
    void shouldContainCoreTableDefinitions() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V1__create_core_tables.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS users");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS stores");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS merchant_members");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS surprise_bag_batches");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS orders");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS order_events");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS payment_attempts");
        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS audit_logs");
        assertThat(sql).contains("CREATE INDEX IF NOT EXISTS idx_stores_location_gist");
    }

    @Test
    void shouldContainReserveRequestTableMigration() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V2__create_order_reserve_requests.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS order_reserve_requests");
        assertThat(sql).contains("idempotency_key VARCHAR(120) NOT NULL UNIQUE");
    }

    @Test
    void shouldContainPickupSlotsMigration() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V3__create_store_pickup_slots.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS store_pickup_slots");
        assertThat(sql).contains("CONSTRAINT chk_store_pickup_slot_time CHECK (start_time < end_time)");
    }

    @Test
    void shouldContainNotificationPreferencesMigration() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V4__create_notification_preferences.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS notification_preferences");
        assertThat(sql).contains("favorite_store_push_enabled BOOLEAN NOT NULL DEFAULT TRUE");
        assertThat(sql).contains("digest_enabled BOOLEAN NOT NULL DEFAULT TRUE");
    }
}
