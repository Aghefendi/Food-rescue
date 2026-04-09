package com.foodrescue.app.shared.audit;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAuditLogRepository implements AuditLogRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAuditLogRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(Long actorUserId,
                       String action,
                       String targetType,
                       String targetId,
                       String ipAddress,
                       String metadata,
                       OffsetDateTime createdAt) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("actorUserId", actorUserId);
        params.addValue("action", action);
        params.addValue("targetType", targetType);
        params.addValue("targetId", targetId);
        params.addValue("ipAddress", ipAddress);
        params.addValue("createdAt", createdAt);

        if (metadata != null && !metadata.isBlank()) {
            params.addValue("metadata", metadata);
            try {
                jdbc.update("""
                    INSERT INTO audit_logs(actor_user_id, action, target_type, target_id, ip_address, metadata, created_at)
                    VALUES (:actorUserId, :action, :targetType, :targetId, :ipAddress, CAST(:metadata AS JSONB), :createdAt)
                    """, params);
                return;
            } catch (DataAccessException ignored) {
                // Fallback path for local/test databases that do not support JSONB cast.
            }
        }

        jdbc.update("""
            INSERT INTO audit_logs(actor_user_id, action, target_type, target_id, ip_address, metadata, created_at)
            VALUES (:actorUserId, :action, :targetType, :targetId, :ipAddress, NULL, :createdAt)
            """, params);
    }

    @Override
    public List<AuditLogEntry> findLatest(int limit) {
        String sql = """
            SELECT
                id,
                actor_user_id,
                action,
                target_type,
                target_id,
                ip_address,
                CAST(metadata AS VARCHAR) AS metadata,
                created_at
            FROM audit_logs
            ORDER BY created_at DESC, id DESC
            LIMIT :limit
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("limit", limit),
            (rs, rowNum) -> new AuditLogEntry(
                rs.getLong("id"),
                rs.getObject("actor_user_id", Long.class),
                rs.getString("action"),
                rs.getString("target_type"),
                rs.getString("target_id"),
                rs.getString("ip_address"),
                rs.getString("metadata"),
                rs.getObject("created_at", OffsetDateTime.class)
            )
        );
    }
}
