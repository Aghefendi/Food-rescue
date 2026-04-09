package com.foodrescue.app;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@ActiveProfiles("integration")
@Testcontainers
@Tag("integration")
public abstract class AbstractIntegrationIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
        DockerImageName.parse("postgis/postgis:16-3.4")
            .asCompatibleSubstituteFor("postgres")
    );

    @SuppressWarnings("resource")
    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>(
        DockerImageName.parse("redis:7-alpine")
    ).withExposedPorts(6379);

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("""
            TRUNCATE TABLE
                notification_jobs,
                notification_preferences,
                device_tokens,
                favorite_stores,
                consents,
                audit_logs,
                payment_attempts,
                order_events,
                order_reserve_requests,
                orders,
                surprise_bag_batches,
                store_pickup_slots,
                merchant_members,
                stores,
                users
            CASCADE
            """);
    }

    protected long insertUser(String phone, String role) {
        jdbcTemplate.update(
            "INSERT INTO users (phone_e164, role, status, created_at) VALUES (?, ?, 'ACTIVE', NOW())",
            phone, role
        );
        return jdbcTemplate.queryForObject(
            "SELECT id FROM users WHERE phone_e164 = ?", Long.class, phone
        );
    }

    protected long insertStoreWithLocation(String legalName, String displayName,
                                           String category, String city,
                                           double latitude, double longitude,
                                           String status) {
        jdbcTemplate.update("""
            INSERT INTO stores (
                legal_name, display_name, category, phone, address_line,
                district, city, location, merchant_status, pickup_policy_text, created_at
            ) VALUES (?, ?, ?, '+100001234567', 'Test Adres', 'Seyhan', ?,
                ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, 'Standart teslim', NOW())
            """,
            legalName, displayName, category, city,
            longitude, latitude, status
        );
        return jdbcTemplate.queryForObject(
            "SELECT id FROM stores WHERE legal_name = ?", Long.class, legalName
        );
    }

    protected long insertPublishedBatch(long storeId, long createdByUserId,
                                        BigDecimal salePrice, int stockTotal,
                                        OffsetDateTime pickupStart, OffsetDateTime pickupEnd,
                                        OffsetDateTime saleEnd) {
        jdbcTemplate.update("""
            INSERT INTO surprise_bag_batches (
                store_id, title, estimated_retail_value, sale_price, currency,
                stock_total, reserved_qty, redeemed_qty, cancelled_qty,
                pickup_start_at, pickup_end_at, sale_end_at,
                status, food_safety_disclaimer, created_by, created_at
            ) VALUES (?, 'Surpriz Paket', 150.00, ?, 'TRY',
                ?, 0, 0, 0, ?, ?, ?, 'PUBLISHED', 'Alerjen bilgisi icin sorunuz', ?, NOW())
            """,
            storeId, salePrice, stockTotal, pickupStart, pickupEnd, saleEnd, createdByUserId
        );
        return jdbcTemplate.queryForObject(
            "SELECT id FROM surprise_bag_batches WHERE store_id = ? ORDER BY id DESC LIMIT 1",
            Long.class, storeId
        );
    }

    protected void insertMerchantMember(long storeId, long userId, String role) {
        jdbcTemplate.update(
            "INSERT INTO merchant_members (store_id, user_id, role, created_at) VALUES (?, ?, ?, NOW())",
            storeId, userId, role
        );
    }

    protected void insertFavoriteStore(long userId, long storeId) {
        jdbcTemplate.update(
            "INSERT INTO favorite_stores (user_id, store_id, created_at) VALUES (?, ?, NOW())",
            userId, storeId
        );
    }
}
