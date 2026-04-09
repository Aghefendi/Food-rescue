package com.foodrescue.app.notifications.repository;

import java.time.OffsetDateTime;

public record FavoriteStoreDetailView(
    Long storeId,
    String displayName,
    String category,
    String city,
    String district,
    OffsetDateTime createdAt
) {
}
