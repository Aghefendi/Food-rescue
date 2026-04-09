package com.foodrescue.app.stores.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodrescue.app.AbstractIntegrationIT;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.AdminRejectStoreRequest;
import com.foodrescue.app.stores.dto.AdminRejectStoreResponse;
import com.foodrescue.app.stores.dto.MerchantApplicationResponse;
import com.foodrescue.app.stores.service.AdminStoreService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StoreOnboardingIT extends AbstractIntegrationIT {

    @Autowired
    private AdminStoreService adminStoreService;

    private long merchantUserId;

    @BeforeEach
    void setUpData() {
        merchantUserId = insertUser("+100001000001", "MERCHANT");
    }

    @Test
    void shouldApproveStoreSuccessfully() {
        long storeId = insertStoreWithLocation(
            "Basvuru Firin", "Basvuru Firin", "BAKERY", "ADANA",
            37.0, 35.32, "PENDING_APPROVAL");

        AdminApproveStoreResponse response = adminStoreService.approveStore(storeId);

        assertThat(response.storeId()).isEqualTo(storeId);
        assertThat(response.merchantStatus()).isEqualTo(StoreStatus.ACTIVE);

        // Verify in DB
        String status = jdbcTemplate.queryForObject(
            "SELECT merchant_status FROM stores WHERE id = ?", String.class, storeId);
        assertThat(status).isEqualTo("ACTIVE");
    }

    @Test
    void shouldRejectStoreWithReason() {
        long storeId = insertStoreWithLocation(
            "Kotu Firin", "Kotu Firin", "BAKERY", "ADANA",
            37.0, 35.32, "PENDING_APPROVAL");

        AdminRejectStoreResponse response = adminStoreService.rejectStore(
            storeId, new AdminRejectStoreRequest("Eksik belgeler"));

        assertThat(response.storeId()).isEqualTo(storeId);
        assertThat(response.merchantStatus()).isEqualTo(StoreStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Eksik belgeler");

        // Verify rejection_reason column (V8 migration)
        String reason = jdbcTemplate.queryForObject(
            "SELECT rejection_reason FROM stores WHERE id = ?", String.class, storeId);
        assertThat(reason).isEqualTo("Eksik belgeler");
    }

    @Test
    void shouldListPendingApplications() {
        insertStoreWithLocation(
            "Pending Firin 1", "Pending Firin 1", "BAKERY", "ADANA",
            37.0, 35.32, "PENDING_APPROVAL");
        insertStoreWithLocation(
            "Pending Firin 2", "Pending Firin 2", "RESTAURANT", "ISTANBUL",
            41.0, 28.97, "PENDING_APPROVAL");
        insertStoreWithLocation(
            "Active Firin", "Active Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");

        List<MerchantApplicationResponse> pending = adminStoreService.getPendingApplications();

        assertThat(pending).hasSize(2);
        assertThat(pending).extracting(MerchantApplicationResponse::displayName)
            .containsExactlyInAnyOrder("Pending Firin 1", "Pending Firin 2");
    }

    @Test
    void shouldRejectApproveOnNonPendingStore() {
        long storeId = insertStoreWithLocation(
            "Active Firin", "Active Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");

        assertThatThrownBy(() -> adminStoreService.approveStore(storeId))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("PENDING_APPROVAL");
    }

    @Test
    void shouldVerifyPickupSlotUniqueConstraint() {
        long storeId = insertStoreWithLocation(
            "Slot Firin", "Slot Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");

        // V7 migration adds unique constraint on (store_id, day_of_week, start_time, end_time)
        jdbcTemplate.update("""
            INSERT INTO store_pickup_slots (store_id, day_of_week, start_time, end_time, is_active, created_at, updated_at)
            VALUES (?, 'MONDAY', '18:00', '20:00', true, NOW(), NOW())
            """, storeId);

        // Same slot should violate unique constraint
        assertThatThrownBy(() -> jdbcTemplate.update("""
            INSERT INTO store_pickup_slots (store_id, day_of_week, start_time, end_time, is_active, created_at, updated_at)
            VALUES (?, 'MONDAY', '18:00', '20:00', true, NOW(), NOW())
            """, storeId))
            .hasMessageContaining("unique");
    }

    @Test
    void shouldVerifyMerchantMemberFKConstraint() {
        long storeId = insertStoreWithLocation(
            "FK Firin", "FK Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");

        // merchant_members FK to users — valid
        insertMerchantMember(storeId, merchantUserId, "OWNER");

        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM merchant_members WHERE store_id = ? AND user_id = ?",
            Integer.class, storeId, merchantUserId);
        assertThat(count).isEqualTo(1);

        // merchant_members unique (store_id, user_id) — duplicate should fail
        assertThatThrownBy(() -> insertMerchantMember(storeId, merchantUserId, "OWNER"))
            .hasMessageContaining("unique")
            .isInstanceOf(Exception.class);
    }
}
