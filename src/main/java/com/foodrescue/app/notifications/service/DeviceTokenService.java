package com.foodrescue.app.notifications.service;

import com.foodrescue.app.notifications.dto.DeviceRegistrationResponse;
import com.foodrescue.app.notifications.dto.InvalidDeviceTokensCleanupResponse;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceTokenService {

    private final NotificationRepository notificationRepository;

    public DeviceTokenService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public DeviceRegistrationResponse registerDeviceToken(Long userId, String token, String platform) {
        String normalizedToken = token.trim();
        String normalizedPlatform = platform.trim().toUpperCase(Locale.ROOT);
        notificationRepository.upsertDeviceToken(userId, normalizedToken, normalizedPlatform, OffsetDateTime.now());
        return new DeviceRegistrationResponse(userId, normalizedToken, normalizedPlatform, true);
    }

    @Transactional
    public InvalidDeviceTokensCleanupResponse cleanupInvalidTokens(List<String> tokens) {
        int deactivatedCount = 0;
        OffsetDateTime now = OffsetDateTime.now();

        for (String token : tokens) {
            if (token == null || token.isBlank()) {
                continue;
            }

            deactivatedCount += notificationRepository.deactivateDeviceToken(token.trim(), now);
        }

        return new InvalidDeviceTokensCleanupResponse(deactivatedCount);
    }
}
