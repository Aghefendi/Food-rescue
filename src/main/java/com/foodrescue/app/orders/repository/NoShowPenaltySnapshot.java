package com.foodrescue.app.orders.repository;

import java.time.OffsetDateTime;

public record NoShowPenaltySnapshot(
    long recentNoShowCount,
    OffsetDateTime latestNoShowAt
) {
}
