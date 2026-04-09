package com.foodrescue.app.shared.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public static String toJson(Map<String, ?> metadata) {
        try {
            return MAPPER.writeValueAsString(metadata);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    @Transactional
    public void log(Long actorUserId,
                    String action,
                    String targetType,
                    String targetId,
                    String ipAddress,
                    String metadata) {
        if (action == null || action.isBlank()) {
            return;
        }

        auditLogRepository.append(
            actorUserId,
            action.trim(),
            targetType,
            targetId,
            ipAddress,
            metadata,
            OffsetDateTime.now()
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> latest(int limit) {
        int boundedLimit = Math.max(1, Math.min(limit, 500));
        return auditLogRepository.findLatest(boundedLimit).stream()
            .map(entry -> new AuditLogResponse(
                entry.id(),
                entry.actorUserId(),
                entry.action(),
                entry.targetType(),
                entry.targetId(),
                entry.ipAddress(),
                entry.metadata(),
                entry.createdAt()
            ))
            .toList();
    }
}
