package com.foodrescue.app.bags.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.bags.domain.BatchStatus;
import com.foodrescue.app.bags.domain.SurpriseBagBatch;
import com.foodrescue.app.bags.dto.BatchCreateRequest;
import com.foodrescue.app.bags.dto.BatchResponse;
import com.foodrescue.app.bags.repository.SurpriseBagBatchRepository;
import com.foodrescue.app.notifications.service.NotificationDispatchService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MerchantBatchServiceTest {

    @Mock
    private SurpriseBagBatchRepository batchRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private NotificationDispatchService notificationDispatchService;

    private MerchantBatchService merchantBatchService;

    @BeforeEach
    void setUp() {
        merchantBatchService = new MerchantBatchService(batchRepository, storeRepository, notificationDispatchService);
    }

    @Test
    void shouldCreateDraftBatch() {
        Store store = activeStore(5L);
        when(storeRepository.findById(5L)).thenReturn(Optional.of(store));
        when(batchRepository.save(any(SurpriseBagBatch.class))).thenAnswer(invocation -> {
            SurpriseBagBatch saved = invocation.getArgument(0);
            saved.setId(21L);
            return saved;
        });

        BatchResponse response = merchantBatchService.createBatch(new BatchCreateRequest(
            5L,
            "Aksam Paket",
            "Gun sonu surpriz",
            BigDecimal.valueOf(180),
            BigDecimal.valueOf(69.90),
            "try",
            5,
            OffsetDateTime.now().plusHours(2),
            OffsetDateTime.now().plusHours(4),
            OffsetDateTime.now().plusHours(1),
            "Alerjen bilgilerini magaza gorevlisinden isteyin.",
            "Gluten icerebilir",
            700L
        ));

        assertThat(response.id()).isEqualTo(21L);
        assertThat(response.status()).isEqualTo(BatchStatus.DRAFT);
        assertThat(response.currency()).isEqualTo("TRY");
    }

    @Test
    void shouldRejectPublishWhenStoreIsNotActive() {
        Store pendingStore = activeStore(5L);
        pendingStore.setMerchantStatus(StoreStatus.PENDING_APPROVAL);

        SurpriseBagBatch batch = batchWithStatus(11L, pendingStore, BatchStatus.DRAFT);
        when(batchRepository.findById(11L)).thenReturn(Optional.of(batch));

        assertThatThrownBy(() -> merchantBatchService.publishBatch(11L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Store must be ACTIVE");
    }

    @Test
    void shouldPublishBatchWhenValid() {
        Store activeStore = activeStore(5L);
        SurpriseBagBatch batch = batchWithStatus(11L, activeStore, BatchStatus.DRAFT);
        batch.setSaleEndAt(OffsetDateTime.now().plusMinutes(30));

        when(batchRepository.findById(11L)).thenReturn(Optional.of(batch));
        when(batchRepository.save(any(SurpriseBagBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BatchResponse response = merchantBatchService.publishBatch(11L);

        assertThat(response.status()).isEqualTo(BatchStatus.PUBLISHED);
        verify(notificationDispatchService).enqueueFavoriteStorePublishedNotifications(5L, 11L);
    }

    private Store activeStore(Long storeId) {
        Store store = new Store();
        store.setId(storeId);
        store.setMerchantStatus(StoreStatus.ACTIVE);
        return store;
    }

    private SurpriseBagBatch batchWithStatus(Long id, Store store, BatchStatus status) {
        SurpriseBagBatch batch = new SurpriseBagBatch();
        batch.setId(id);
        batch.setStore(store);
        batch.setTitle("Test Batch");
        batch.setEstimatedRetailValue(BigDecimal.valueOf(200));
        batch.setSalePrice(BigDecimal.valueOf(80));
        batch.setCurrency("TRY");
        batch.setStockTotal(10);
        batch.setReservedQty(0);
        batch.setRedeemedQty(0);
        batch.setCancelledQty(0);
        batch.setPickupStartAt(OffsetDateTime.now().plusHours(2));
        batch.setPickupEndAt(OffsetDateTime.now().plusHours(4));
        batch.setSaleEndAt(OffsetDateTime.now().plusHours(1));
        batch.setStatus(status);
        batch.setFoodSafetyDisclaimer("Test disclaimer");
        batch.setCreatedBy(1L);
        batch.setCreatedAt(OffsetDateTime.now());
        return batch;
    }
}
