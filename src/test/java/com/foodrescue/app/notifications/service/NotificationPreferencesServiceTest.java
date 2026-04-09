package com.foodrescue.app.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.foodrescue.app.notifications.dto.NotificationPreferencesResponse;
import com.foodrescue.app.notifications.dto.NotificationPreferencesUpdateRequest;
import com.foodrescue.app.notifications.repository.NotificationPreferencesSnapshot;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferencesServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private NotificationPreferencesService notificationPreferencesService;

    @BeforeEach
    void setUp() {
        notificationPreferencesService = new NotificationPreferencesService(notificationRepository);
    }

    @Test
    void shouldUpsertPreferences() {
        when(notificationRepository.upsertNotificationPreferences(eq(101L), eq(true), eq(false), any()))
            .thenReturn(new NotificationPreferencesSnapshot(101L, true, false));

        NotificationPreferencesResponse response = notificationPreferencesService.updatePreferences(
            101L,
            new NotificationPreferencesUpdateRequest(true, false)
        );

        assertThat(response.userId()).isEqualTo(101L);
        assertThat(response.favoriteStorePushEnabled()).isTrue();
        assertThat(response.digestEnabled()).isFalse();
    }
}
