package com.foodrescue.app.notifications.repository;

public record NotificationPreferencesSnapshot(
    Long userId,
    boolean favoriteStorePushEnabled,
    boolean digestEnabled
) {
}
