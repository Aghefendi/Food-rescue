package com.foodrescue.app.notifications.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.foodrescue.app.AbstractIntegrationIT;
import com.foodrescue.app.notifications.service.NotificationDispatchService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class NotificationDispatchIT extends AbstractIntegrationIT {

    @Autowired
    private NotificationDispatchService notificationDispatchService;

    private long merchantUserId;
    private long storeId;

    @BeforeEach
    void setUpData() {
        merchantUserId = insertUser("+100001000001", "MERCHANT");
        storeId = insertStoreWithLocation(
            "Bildirim Firin", "Bildirim Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");
    }

    @Test
    void shouldEnqueueNotificationsForFavoriteStoreUsers() {
        long customer1 = insertUser("+100002000001", "CUSTOMER");
        long customer2 = insertUser("+100002000002", "CUSTOMER");
        insertFavoriteStore(customer1, storeId);
        insertFavoriteStore(customer2, storeId);

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        notificationDispatchService.enqueueFavoriteStorePublishedNotifications(storeId, batchId);

        // Verify notification_jobs created with JSONB payload
        Integer jobCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notification_jobs WHERE type = 'FAVORITE_STORE_PUBLISHED'",
            Integer.class);
        assertThat(jobCount).isEqualTo(2);

        // Verify JSONB payload contains correct storeId and batchId
        Integer payloadMatch = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notification_jobs"
            + " WHERE type = 'FAVORITE_STORE_PUBLISHED'"
            + " AND payload::text LIKE '%" + storeId + "%'"
            + " AND payload::text LIKE '%" + batchId + "%'",
            Integer.class);
        assertThat(payloadMatch).isEqualTo(2);
    }

    @Test
    void shouldNotEnqueueForNonFavoriteUsers() {
        insertUser("+100002000001", "CUSTOMER");
        // Customer does NOT favorite this store

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        notificationDispatchService.enqueueFavoriteStorePublishedNotifications(storeId, batchId);

        Integer jobCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notification_jobs WHERE type = 'FAVORITE_STORE_PUBLISHED'",
            Integer.class);
        assertThat(jobCount).isEqualTo(0);
    }

    @Test
    void shouldEnqueueOnlyForCorrectStore() {
        long customer = insertUser("+100002000001", "CUSTOMER");
        long otherStoreId = insertStoreWithLocation(
            "Diger Firin", "Diger Firin", "RESTAURANT", "ISTANBUL",
            41.0, 28.97, "ACTIVE");

        // Customer favorites the OTHER store, not ours
        insertFavoriteStore(customer, otherStoreId);

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        notificationDispatchService.enqueueFavoriteStorePublishedNotifications(storeId, batchId);

        Integer jobCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notification_jobs WHERE type = 'FAVORITE_STORE_PUBLISHED'",
            Integer.class);
        assertThat(jobCount).isEqualTo(0);
    }

    @Test
    void shouldVerifyFavoriteStoresIndexUsed() {
        // V10 migration created idx_favorite_stores_store_id
        // Verify the index exists
        Integer indexCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*) FROM pg_indexes
            WHERE tablename = 'favorite_stores' AND indexname = 'idx_favorite_stores_store_id'
            """, Integer.class);
        assertThat(indexCount).isEqualTo(1);
    }

    @Test
    void shouldVerifyConsentsUserIdIndexExists() {
        // V11 migration created idx_consents_user_id
        Integer indexCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*) FROM pg_indexes
            WHERE tablename = 'consents' AND indexname = 'idx_consents_user_id'
            """, Integer.class);
        assertThat(indexCount).isEqualTo(1);
    }
}
