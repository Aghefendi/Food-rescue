package com.foodrescue.app.notifications.service;

import com.foodrescue.app.notifications.dto.NotificationPreferencesResponse;
import com.foodrescue.app.notifications.dto.NotificationPreferencesUpdateRequest;
import com.foodrescue.app.notifications.repository.NotificationPreferencesSnapshot;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferencesService {

    private final NotificationRepository notificationRepository;

    public NotificationPreferencesService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public NotificationPreferencesResponse updatePreferences(Long userId, NotificationPreferencesUpdateRequest request) {
        NotificationPreferencesSnapshot snapshot = notificationRepository.upsertNotificationPreferences(
            userId,
            request.favoriteStorePushEnabled(),
            request.digestEnabled(),
            OffsetDateTime.now()
        );

        return new NotificationPreferencesResponse(
            snapshot.userId(),
            snapshot.favoriteStorePushEnabled(),
            snapshot.digestEnabled()
        );
    }
}
