package com.foodrescue.app.stores.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.MerchantMember;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.MerchantOnboardingResponse;
import com.foodrescue.app.stores.dto.MerchantStoreOnboardingRequest;
import com.foodrescue.app.stores.dto.PickupSlotRequest;
import com.foodrescue.app.stores.dto.PickupSlotsUpdateRequest;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import com.foodrescue.app.stores.repository.StorePickupSlotRepository;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MerchantStoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private MerchantMemberRepository merchantMemberRepository;

    @Mock
    private StorePickupSlotRepository storePickupSlotRepository;

    @Mock
    private TurkeyGeocodingService geocodingService;

    private MerchantStoreService merchantStoreService;

    @BeforeEach
    void setUp() {
        merchantStoreService = new MerchantStoreService(storeRepository, merchantMemberRepository, storePickupSlotRepository, geocodingService);
    }

    @Test
    void shouldCreatePendingStoreAndOwnerMembershipOnOnboard() {
        when(storeRepository.save(any(Store.class))).thenAnswer(invocation -> {
            Store saved = invocation.getArgument(0);
            saved.setId(88L);
            return saved;
        });
        when(storeRepository.existsById(88L)).thenReturn(true);

        MerchantStoreOnboardingRequest request = new MerchantStoreOnboardingRequest(
            17L,
            "Beyaz Firin Ltd.",
            "Beyaz Firin",
            "BAKERY",
            "+100551112233",
            "Cemalpasa Mah. 1",
            "Seyhan",
            "Adana",
            "Pickup 18:00-21:00",
            List.of(new PickupSlotRequest(DayOfWeek.MONDAY, "18:00", "21:00"))
        );

        MerchantOnboardingResponse response = merchantStoreService.onboard(request);

        assertThat(response.storeId()).isEqualTo(88L);
        assertThat(response.merchantStatus()).isEqualTo(StoreStatus.PENDING_APPROVAL);
        verify(merchantMemberRepository).save(any(MerchantMember.class));
        verify(storePickupSlotRepository).saveAll(anyList());
    }

    @Test
    void shouldRejectOverlappingPickupSlots() {
        when(storeRepository.existsById(7L)).thenReturn(true);

        PickupSlotsUpdateRequest request = new PickupSlotsUpdateRequest(List.of(
            new PickupSlotRequest(DayOfWeek.FRIDAY, "18:00", "20:00"),
            new PickupSlotRequest(DayOfWeek.FRIDAY, "19:30", "21:00")
        ));

        assertThatThrownBy(() -> merchantStoreService.replacePickupSlots(7L, request))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("overlapping pickup slot");

        verify(storePickupSlotRepository, never()).saveAll(anyList());
    }

    @Test
    void shouldThrowWhenUpdatingUnknownStore() {
        when(storeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> merchantStoreService.updateStore(999L,
            new com.foodrescue.app.stores.dto.MerchantStoreUpdateRequest(
                "+100551112233",
                "Adres",
                "Seyhan",
                "Adana",
                "Policy"
            )
        )).isInstanceOf(ResourceNotFoundException.class);
    }
}
