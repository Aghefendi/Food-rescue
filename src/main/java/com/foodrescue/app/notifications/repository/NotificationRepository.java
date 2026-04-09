package com.foodrescue.app.notifications.repository;

import java.time.OffsetDateTime;
import java.util.List;

public interface NotificationRepository {

    boolean storeExists(Long storeId);

    boolean addFavoriteStore(Long customerUserId, Long storeId);

    boolean removeFavoriteStore(Long customerUserId, Long storeId);

    void upsertDeviceToken(Long userId, String token, String platform, OffsetDateTime now);

    int deactivateDeviceToken(String token, OffsetDateTime now);

    NotificationPreferencesSnapshot upsertNotificationPreferences(Long userId,
                                                                  boolean favoriteStorePushEnabled,
                                                                  boolean digestEnabled,
                                                                  OffsetDateTime now);

    List<Long> findFavoriteStoreNotificationRecipients(Long storeId);

    List<Long> findDigestRecipients(int limit);

    void enqueueNotificationJob(String type, String status, String payload, OffsetDateTime scheduledAt, OffsetDateTime createdAt);

    List<FavoriteStoreDetailView> findFavoriteStores(Long userId);
}
