package com.foodrescue.app.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.notifications.repository.NotificationRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationDispatchServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private NotificationDispatchService notificationDispatchService;

    @BeforeEach
    void setUp() {
        notificationDispatchService = new NotificationDispatchService(notificationRepository);
    }

    @Test
    void shouldEnqueueFavoriteStorePublishedNotifications() {
        when(notificationRepository.findFavoriteStoreNotificationRecipients(11L)).thenReturn(List.of(101L, 202L));

        notificationDispatchService.enqueueFavoriteStorePublishedNotifications(11L, 33L);

        verify(notificationRepository, times(2))
            .enqueueNotificationJob(eq("FAVORITE_STORE_PUBLISHED"), eq("PENDING"), any(), any(), any());
    }

    @Test
    void shouldEnqueueDigestNotifications() {
        when(notificationRepository.findDigestRecipients(50)).thenReturn(List.of(101L, 202L, 303L));

        int count = notificationDispatchService.enqueueDigestNotifications(50);

        assertThat(count).isEqualTo(3);
        verify(notificationRepository, times(3))
            .enqueueNotificationJob(eq("FAVORITE_DIGEST"), eq("PENDING"), any(), any(), any());
    }
}
