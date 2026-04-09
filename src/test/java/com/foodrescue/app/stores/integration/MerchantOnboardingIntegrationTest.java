package com.foodrescue.app.stores.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.MerchantOnboardingResponse;
import com.foodrescue.app.stores.dto.MerchantStoreOnboardingRequest;
import com.foodrescue.app.stores.dto.PickupSlotRequest;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import com.foodrescue.app.stores.repository.StorePickupSlotRepository;
import com.foodrescue.app.stores.repository.StoreRepository;
import com.foodrescue.app.stores.service.AdminStoreService;
import com.foodrescue.app.stores.service.MerchantStoreService;
import java.time.DayOfWeek;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class MerchantOnboardingIntegrationTest {

    @Autowired
    private MerchantStoreService merchantStoreService;

    @Autowired
    private AdminStoreService adminStoreService;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private MerchantMemberRepository merchantMemberRepository;

    @Autowired
    private StorePickupSlotRepository storePickupSlotRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        safeDelete("order_events");
        safeDelete("orders");
        safeDelete("order_reserve_requests");
        safeDelete("surprise_bag_batches");
        safeDelete("store_pickup_slots");
        safeDelete("merchant_members");
        safeDelete("stores");
    }

    @Test
    void shouldOnboardThenApproveStore() {
        MerchantOnboardingResponse onboarding = merchantStoreService.onboard(new MerchantStoreOnboardingRequest(
            77L,
            "Beyaz Firin Ltd.",
            "Beyaz Firin",
            "BAKERY",
            "+100551112233",
            "Cemalpasa Mah. 1",
            "Seyhan",
            "Adana",
            "Pickup 18:00-21:00",
            List.of(new PickupSlotRequest(DayOfWeek.MONDAY, "18:00", "21:00"))
        ));

        Store createdStore = storeRepository.findById(onboarding.storeId()).orElseThrow();
        assertThat(createdStore.getMerchantStatus()).isEqualTo(StoreStatus.PENDING_APPROVAL);
        assertThat(merchantMemberRepository.findByUserId(77L)).hasSize(1);
        assertThat(storePickupSlotRepository.findByStoreIdOrderByDayOfWeekAscStartTimeAsc(onboarding.storeId())).hasSize(1);

        AdminApproveStoreResponse approval = adminStoreService.approveStore(onboarding.storeId());
        Store approvedStore = storeRepository.findById(approval.storeId()).orElseThrow();

        assertThat(approval.merchantStatus()).isEqualTo(StoreStatus.ACTIVE);
        assertThat(approvedStore.getMerchantStatus()).isEqualTo(StoreStatus.ACTIVE);
    }

    private void safeDelete(String tableName) {
        try {
            jdbcTemplate.execute("DELETE FROM " + tableName);
        } catch (DataAccessException ignored) {
            // Some tables are created only by specific tests.
        }
    }
}
