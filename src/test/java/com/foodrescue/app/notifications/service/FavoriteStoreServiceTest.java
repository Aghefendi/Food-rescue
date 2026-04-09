package com.foodrescue.app.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.foodrescue.app.notifications.dto.FavoriteStoreResponse;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import com.foodrescue.app.shared.exception.ErrorCode;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FavoriteStoreServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private FavoriteStoreService favoriteStoreService;

    @BeforeEach
    void setUp() {
        favoriteStoreService = new FavoriteStoreService(notificationRepository);
    }

    @Test
    void shouldAddFavoriteStore() {
        when(notificationRepository.storeExists(11L)).thenReturn(true);

        FavoriteStoreResponse response = favoriteStoreService.addFavoriteStore(101L, 11L);

        assertThat(response.customerUserId()).isEqualTo(101L);
        assertThat(response.storeId()).isEqualTo(11L);
        assertThat(response.favorited()).isTrue();
    }

    @Test
    void shouldRemoveFavoriteStore() {
        when(notificationRepository.storeExists(11L)).thenReturn(true);

        FavoriteStoreResponse response = favoriteStoreService.removeFavoriteStore(101L, 11L);

        assertThat(response.favorited()).isFalse();
    }

    @Test
    void shouldThrowWhenStoreMissing() {
        when(notificationRepository.storeExists(999L)).thenReturn(false);

        assertThatThrownBy(() -> favoriteStoreService.addFavoriteStore(101L, 999L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Store not found")
            .satisfies(ex -> assertThat(((ResourceNotFoundException) ex).getErrorCode())
                .isEqualTo(ErrorCode.STORE_NOT_FOUND));
    }
}
