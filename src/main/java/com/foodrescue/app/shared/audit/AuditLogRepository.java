package com.foodrescue.app.shared.audit;

import java.time.OffsetDateTime;
import java.util.List;

public interface AuditLogRepository {

    void append(Long actorUserId,
                String action,
                String targetType,
                String targetId,
                String ipAddress,
                String metadata,
                OffsetDateTime createdAt);

    List<AuditLogEntry> findLatest(int limit);
}
