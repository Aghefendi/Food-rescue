package com.foodrescue.app.discovery.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.foodrescue.app.AbstractIntegrationIT;
import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import com.foodrescue.app.discovery.repository.DiscoveryRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DiscoveryIT extends AbstractIntegrationIT {

    @Autowired
    private DiscoveryRepository discoveryRepository;

    // Adana merkez
    private static final double CENTER_LAT = 37.0000;
    private static final double CENTER_LNG = 35.3213;

    // ~5km kuzey
    private static final double NEAR_LAT = 37.0450;
    private static final double NEAR_LNG = 35.3213;

    // ~50km kuzey
    private static final double FAR_LAT = 37.4500;
    private static final double FAR_LNG = 35.3213;

    private long merchantUserId;

    @BeforeEach
    void setUpData() {
        merchantUserId = insertUser("+100001000001", "MERCHANT");
    }

    @Test
    void shouldReturnNearbyBagsWithinRadius() {
        long storeCenter = insertStoreWithLocation(
            "Merkez Firin", "Merkez Firin", "BAKERY", "ADANA",
            CENTER_LAT, CENTER_LNG, "ACTIVE");
        long storeNear = insertStoreWithLocation(
            "Yakin Firin", "Yakin Firin", "BAKERY", "ADANA",
            NEAR_LAT, NEAR_LNG, "ACTIVE");
        long storeFar = insertStoreWithLocation(
            "Uzak Firin", "Uzak Firin", "BAKERY", "ADANA",
            FAR_LAT, FAR_LNG, "ACTIVE");

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        insertPublishedBatch(storeCenter, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        insertPublishedBatch(storeNear, merchantUserId, BigDecimal.valueOf(59.90), 3,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        insertPublishedBatch(storeFar, merchantUserId, BigDecimal.valueOf(39.90), 2,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        // 10km radius — should include center (~0m) and near (~5km), exclude far (~50km)
        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 10_000, 50, 0, null, null, null
        );

        assertThat(results).hasSize(2);
        assertThat(results.get(0).storeDisplayName()).isEqualTo("Merkez Firin");
        assertThat(results.get(1).storeDisplayName()).isEqualTo("Yakin Firin");
        assertThat(results.get(0).distanceMeters()).isLessThan(100);
        assertThat(results.get(1).distanceMeters()).isBetween(4000.0, 6000.0);
    }

    @Test
    void shouldReturnOnlyClosestWithSmallRadius() {
        long storeCenter = insertStoreWithLocation(
            "Merkez Firin", "Merkez Firin", "BAKERY", "ADANA",
            CENTER_LAT, CENTER_LNG, "ACTIVE");
        long storeNear = insertStoreWithLocation(
            "Yakin Firin", "Yakin Firin", "BAKERY", "ADANA",
            NEAR_LAT, NEAR_LNG, "ACTIVE");

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        insertPublishedBatch(storeCenter, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        insertPublishedBatch(storeNear, merchantUserId, BigDecimal.valueOf(59.90), 3,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        // 1km radius — should include only center
        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 1_000, 50, 0, null, null, null
        );

        assertThat(results).hasSize(1);
        assertThat(results.get(0).storeDisplayName()).isEqualTo("Merkez Firin");
    }

    @Test
    void shouldFilterByCategory() {
        long bakery = insertStoreWithLocation(
            "Firin", "Firin", "BAKERY", "ADANA",
            CENTER_LAT, CENTER_LNG, "ACTIVE");
        long restaurant = insertStoreWithLocation(
            "Restoran", "Restoran", "RESTAURANT", "ADANA",
            CENTER_LAT + 0.001, CENTER_LNG, "ACTIVE");

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        insertPublishedBatch(bakery, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        insertPublishedBatch(restaurant, merchantUserId, BigDecimal.valueOf(69.90), 3,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 10_000, 50, 0, "BAKERY", null, null
        );

        assertThat(results).hasSize(1);
        assertThat(results.get(0).storeDisplayName()).isEqualTo("Firin");
    }

    @Test
    void shouldExcludeSoldOutBatches() {
        long store = insertStoreWithLocation(
            "Firin", "Firin", "BAKERY", "ADANA",
            CENTER_LAT, CENTER_LNG, "ACTIVE");

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        // Insert batch with stock=1 then mark it fully reserved
        long batchId = insertPublishedBatch(store, merchantUserId, BigDecimal.valueOf(49.90), 1,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        jdbcTemplate.update("UPDATE surprise_bag_batches SET reserved_qty = 1 WHERE id = ?", batchId);

        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 10_000, 50, 0, null, null, null
        );

        assertThat(results).isEmpty();
    }

    @Test
    void shouldExcludeExpiredSaleEnd() {
        long store = insertStoreWithLocation(
            "Firin", "Firin", "BAKERY", "ADANA",
            CENTER_LAT, CENTER_LNG, "ACTIVE");

        // sale_end_at in the past
        OffsetDateTime yesterday = OffsetDateTime.now().minusDays(1);
        insertPublishedBatch(store, merchantUserId, BigDecimal.valueOf(49.90), 5,
            yesterday, yesterday.plusHours(2), yesterday.minusHours(3));

        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 10_000, 50, 0, null, null, null
        );

        assertThat(results).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenNoStoresInRadius() {
        long store = insertStoreWithLocation(
            "Uzak Firin", "Uzak Firin", "BAKERY", "ADANA",
            FAR_LAT, FAR_LNG, "ACTIVE");

        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        insertPublishedBatch(store, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        List<DiscoveryBagResponse> results = discoveryRepository.findNearbyBags(
            CENTER_LAT, CENTER_LNG, 1_000, 50, 0, null, null, null
        );

        assertThat(results).isEmpty();
    }
}
