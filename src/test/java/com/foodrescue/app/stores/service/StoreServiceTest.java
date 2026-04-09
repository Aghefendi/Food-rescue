package com.foodrescue.app.stores.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @InjectMocks
    private StoreService storeService;

    @Test
    void shouldReturnStoreDetailWhenStoreExists() {
        Store store = new Store();
        store.setId(12L);
        store.setDisplayName("Beyaz Firin");
        store.setCategory("BAKERY");
        store.setPhone("+100551112233");
        store.setAddressLine("Cemalpasa Mah. 1");
        store.setDistrict("Seyhan");
        store.setCity("Adana");
        store.setMerchantStatus(StoreStatus.ACTIVE);
        store.setPickupPolicyText("Pickup penceresine 30 dk tolerans vardir.");
        store.setCreatedAt(OffsetDateTime.now());

        when(storeRepository.findById(12L)).thenReturn(Optional.of(store));

        StoreDetailResponse result = storeService.getStoreDetail(12L);

        assertThat(result.id()).isEqualTo(12L);
        assertThat(result.displayName()).isEqualTo("Beyaz Firin");
        assertThat(result.merchantStatus()).isEqualTo(StoreStatus.ACTIVE);
    }

    @Test
    void shouldThrowWhenStoreDoesNotExist() {
        when(storeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> storeService.getStoreDetail(999L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Store not found: 999");
    }
}
