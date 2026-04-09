package com.foodrescue.app.stores.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.MerchantMember;
import com.foodrescue.app.stores.domain.MerchantMemberRole;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.AdminRejectStoreRequest;
import com.foodrescue.app.stores.dto.AdminRejectStoreResponse;
import com.foodrescue.app.stores.dto.MerchantApplicationResponse;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminStoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private MerchantMemberRepository merchantMemberRepository;

    @Mock
    private UserRepository userRepository;

    private AdminStoreService adminStoreService;

    @BeforeEach
    void setUp() {
        adminStoreService = new AdminStoreService(storeRepository, merchantMemberRepository, userRepository);
    }

    @Test
    void shouldReturnPendingApplications() {
        Store pending = buildStore(1L, "Test Store", StoreStatus.PENDING_APPROVAL);
        when(storeRepository.findByMerchantStatusOrderByCreatedAtAsc(StoreStatus.PENDING_APPROVAL))
            .thenReturn(List.of(pending));

        List<MerchantApplicationResponse> result = adminStoreService.getPendingApplications();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).storeId()).isEqualTo(1L);
        assertThat(result.get(0).displayName()).isEqualTo("Test Store");
        assertThat(result.get(0).city()).isEqualTo("Adana");
        assertThat(result.get(0).district()).isEqualTo("Seyhan");
    }

    @Test
    void shouldReturnEmptyListWhenNoPendingApplications() {
        when(storeRepository.findByMerchantStatusOrderByCreatedAtAsc(StoreStatus.PENDING_APPROVAL))
            .thenReturn(List.of());

        List<MerchantApplicationResponse> result = adminStoreService.getPendingApplications();

        assertThat(result).isEmpty();
    }

    @Test
    void shouldApproveStoreInPendingStatus() {
        Store store = buildStore(5L, "Beyaz Firin", StoreStatus.PENDING_APPROVAL);
        store.setRejectionReason("old reason");
        when(storeRepository.findById(5L)).thenReturn(Optional.of(store));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        MerchantMember owner = new MerchantMember();
        owner.setStoreId(5L);
        owner.setUserId(10L);
        owner.setRole(MerchantMemberRole.OWNER);
        when(merchantMemberRepository.findByStoreIdAndRole(5L, MerchantMemberRole.OWNER))
            .thenReturn(Optional.of(owner));

        User user = new User("+100551112233", "CUSTOMER", "ACTIVE");
        try {
            var idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(user, 10L);
        } catch (Exception ignored) { }
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminApproveStoreResponse response = adminStoreService.approveStore(5L);

        assertThat(response.storeId()).isEqualTo(5L);
        assertThat(response.merchantStatus()).isEqualTo(StoreStatus.ACTIVE);
        assertThat(store.getMerchantStatus()).isEqualTo(StoreStatus.ACTIVE);
        assertThat(store.getRejectionReason()).isNull();
        assertThat(store.getUpdatedAt()).isNotNull();
        assertThat(user.getRole()).isEqualTo("MERCHANT");
        verify(storeRepository).save(store);
        verify(userRepository).save(user);
    }

    @Test
    void shouldThrowNotFoundWhenApprovingNonExistentStore() {
        when(storeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminStoreService.approveStore(999L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("999");
    }

    @Test
    void shouldThrowConflictWhenApprovingAlreadyActiveStore() {
        Store store = buildStore(5L, "Beyaz Firin", StoreStatus.ACTIVE);
        when(storeRepository.findById(5L)).thenReturn(Optional.of(store));

        assertThatThrownBy(() -> adminStoreService.approveStore(5L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("PENDING_APPROVAL")
            .hasMessageContaining("ACTIVE");
    }

    @Test
    void shouldThrowConflictWhenApprovingRejectedStore() {
        Store store = buildStore(5L, "Beyaz Firin", StoreStatus.REJECTED);
        when(storeRepository.findById(5L)).thenReturn(Optional.of(store));

        assertThatThrownBy(() -> adminStoreService.approveStore(5L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("REJECTED");
    }

    @Test
    void shouldRejectStoreInPendingStatus() {
        Store store = buildStore(7L, "Kirmizi Cafe", StoreStatus.PENDING_APPROVAL);
        when(storeRepository.findById(7L)).thenReturn(Optional.of(store));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminRejectStoreRequest request = new AdminRejectStoreRequest("Missing food license");
        AdminRejectStoreResponse response = adminStoreService.rejectStore(7L, request);

        assertThat(response.storeId()).isEqualTo(7L);
        assertThat(response.merchantStatus()).isEqualTo(StoreStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Missing food license");
        assertThat(store.getRejectionReason()).isEqualTo("Missing food license");
        assertThat(store.getUpdatedAt()).isNotNull();
        verify(storeRepository).save(store);
    }

    @Test
    void shouldThrowNotFoundWhenRejectingNonExistentStore() {
        when(storeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminStoreService.rejectStore(999L, new AdminRejectStoreRequest("reason")))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("999");
    }

    @Test
    void shouldThrowConflictWhenRejectingAlreadyActiveStore() {
        Store store = buildStore(7L, "Kirmizi Cafe", StoreStatus.ACTIVE);
        when(storeRepository.findById(7L)).thenReturn(Optional.of(store));

        assertThatThrownBy(() -> adminStoreService.rejectStore(7L, new AdminRejectStoreRequest("reason")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("ACTIVE");
    }

    private Store buildStore(Long id, String displayName, StoreStatus status) {
        Store store = new Store();
        store.setId(id);
        store.setDisplayName(displayName);
        store.setLegalName(displayName + " Ltd.");
        store.setCategory("BAKERY");
        store.setPhone("+100551112233");
        store.setAddressLine("Test Address");
        store.setDistrict("Seyhan");
        store.setCity("Adana");
        store.setMerchantStatus(status);
        store.setPickupPolicyText("Pickup 18-21");
        store.setCreatedAt(OffsetDateTime.now());
        return store;
    }
}
