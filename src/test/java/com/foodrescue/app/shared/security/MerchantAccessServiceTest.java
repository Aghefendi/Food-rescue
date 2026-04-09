package com.foodrescue.app.shared.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.foodrescue.app.bags.domain.SurpriseBagBatch;
import com.foodrescue.app.bags.repository.SurpriseBagBatchRepository;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MerchantAccessServiceTest {

    @Mock
    private MerchantMemberRepository merchantMemberRepository;

    @Mock
    private SurpriseBagBatchRepository surpriseBagBatchRepository;

    private MerchantAccessService merchantAccessService;

    @BeforeEach
    void setUp() {
        merchantAccessService = new MerchantAccessService(merchantMemberRepository, surpriseBagBatchRepository);
    }

    @Test
    void shouldAllowAccessWhenActorIsMemberOfStore() {
        when(merchantMemberRepository.existsByStoreIdAndUserId(10L, 42L)).thenReturn(true);

        assertThatCode(() -> merchantAccessService.assertStoreAccess(42L, 10L))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldDenyAccessWhenActorIsNotMemberOfStore() {
        when(merchantMemberRepository.existsByStoreIdAndUserId(10L, 42L)).thenReturn(false);

        assertThatThrownBy(() -> merchantAccessService.assertStoreAccess(42L, 10L))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("10");
    }

    @Test
    void shouldAllowBatchAccessWhenActorIsMemberOfBatchStore() {
        Store store = new Store();
        store.setId(10L);

        SurpriseBagBatch batch = new SurpriseBagBatch();
        batch.setStore(store);

        when(surpriseBagBatchRepository.findById(55L)).thenReturn(Optional.of(batch));
        when(merchantMemberRepository.existsByStoreIdAndUserId(10L, 42L)).thenReturn(true);

        assertThatCode(() -> merchantAccessService.assertBatchAccess(42L, 55L))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldDenyBatchAccessWhenActorIsNotMemberOfBatchStore() {
        Store store = new Store();
        store.setId(10L);

        SurpriseBagBatch batch = new SurpriseBagBatch();
        batch.setStore(store);

        when(surpriseBagBatchRepository.findById(55L)).thenReturn(Optional.of(batch));
        when(merchantMemberRepository.existsByStoreIdAndUserId(10L, 42L)).thenReturn(false);

        assertThatThrownBy(() -> merchantAccessService.assertBatchAccess(42L, 55L))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("10");
    }

    @Test
    void shouldThrowNotFoundWhenBatchDoesNotExist() {
        when(surpriseBagBatchRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> merchantAccessService.assertBatchAccess(42L, 999L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("999");
    }
}
