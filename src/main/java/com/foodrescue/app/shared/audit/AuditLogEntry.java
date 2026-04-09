package com.foodrescue.app.shared.audit;

import java.time.OffsetDateTime;

public record AuditLogEntry(
    Long id,
    Long actorUserId,
    String action,
    String targetType,
    String targetId,
    String ipAddress,
    String metadata,
    OffsetDateTime createdAt
) {
}
