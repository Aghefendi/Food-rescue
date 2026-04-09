package com.foodrescue.app.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.foodrescue.app.notifications.dto.DeviceRegistrationResponse;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeviceTokenServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private DeviceTokenService deviceTokenService;

    @BeforeEach
    void setUp() {
        deviceTokenService = new DeviceTokenService(notificationRepository);
    }

    @Test
    void shouldRegisterDeviceToken() {
        DeviceRegistrationResponse response = deviceTokenService.registerDeviceToken(101L, " token-1 ", "web_push");

        verify(notificationRepository).upsertDeviceToken(eq(101L), eq("token-1"), eq("WEB_PUSH"), org.mockito.ArgumentMatchers.any());
        assertThat(response.token()).isEqualTo("token-1");
        assertThat(response.platform()).isEqualTo("WEB_PUSH");
        assertThat(response.active()).isTrue();
    }

    @Test
    void shouldCleanupInvalidTokens() {
        when(notificationRepository.deactivateDeviceToken(eq("token-a"), org.mockito.ArgumentMatchers.any())).thenReturn(1);
        when(notificationRepository.deactivateDeviceToken(eq("token-b"), org.mockito.ArgumentMatchers.any())).thenReturn(0);

        int deactivated = deviceTokenService.cleanupInvalidTokens(java.util.List.of("token-a", "token-b", "  ")).deactivatedCount();

        assertThat(deactivated).isEqualTo(1);
    }
}
