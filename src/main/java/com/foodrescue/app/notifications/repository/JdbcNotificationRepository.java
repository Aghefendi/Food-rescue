package com.foodrescue.app.notifications.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcNotificationRepository implements NotificationRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcNotificationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean storeExists(Long storeId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM stores WHERE id = :storeId)";
        Boolean exists = jdbc.queryForObject(sql, new MapSqlParameterSource("storeId", storeId), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean addFavoriteStore(Long customerUserId, Long storeId) {
        String sql = """
            INSERT INTO favorite_stores(user_id, store_id, created_at)
            VALUES (:userId, :storeId, :createdAt)
            """;

        try {
            int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
                "userId", customerUserId,
                "storeId", storeId,
                "createdAt", OffsetDateTime.now()
            )));
            return updated == 1;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    @Override
    public boolean removeFavoriteStore(Long customerUserId, Long storeId) {
        String sql = """
            DELETE FROM favorite_stores
            WHERE user_id = :userId
              AND store_id = :storeId
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "userId", customerUserId,
            "storeId", storeId
        )));
        return updated == 1;
    }

    @Override
    public void upsertDeviceToken(Long userId, String token, String platform, OffsetDateTime now) {
        String updateSql = """
            UPDATE device_tokens
            SET user_id = :userId,
                platform = :platform,
                is_active = true,
                last_seen_at = :now
            WHERE token = :token
            """;

        int updated = jdbc.update(updateSql, new MapSqlParameterSource(Map.of(
            "userId", userId,
            "token", token,
            "platform", platform,
            "now", now
        )));

        if (updated > 0) {
            return;
        }

        String insertSql = """
            INSERT INTO device_tokens (user_id, token, platform, is_active, created_at, last_seen_at)
            VALUES (:userId, :token, :platform, true, :now, :now)
            """;

        try {
            jdbc.update(insertSql, new MapSqlParameterSource(Map.of(
                "userId", userId,
                "token", token,
                "platform", platform,
                "now", now
            )));
        } catch (DuplicateKeyException ignored) {
            // If another request inserted the token concurrently, update to current values.
            jdbc.update(updateSql, new MapSqlParameterSource(Map.of(
                "userId", userId,
                "token", token,
                "platform", platform,
                "now", now
            )));
        }
    }

    @Override
    public int deactivateDeviceToken(String token, OffsetDateTime now) {
        String sql = """
            UPDATE device_tokens
            SET is_active = false,
                last_seen_at = :now
            WHERE token = :token
              AND is_active = true
            """;

        return jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "token", token,
            "now", now
        )));
    }

    @Override
    public NotificationPreferencesSnapshot upsertNotificationPreferences(Long userId,
                                                                         boolean favoriteStorePushEnabled,
                                                                         boolean digestEnabled,
                                                                         OffsetDateTime now) {
        String updateSql = """
            UPDATE notification_preferences
            SET favorite_store_push_enabled = :favoriteStorePushEnabled,
                digest_enabled = :digestEnabled,
                updated_at = :updatedAt
            WHERE user_id = :userId
            """;

        int updated = jdbc.update(updateSql, new MapSqlParameterSource(Map.of(
            "userId", userId,
            "favoriteStorePushEnabled", favoriteStorePushEnabled,
            "digestEnabled", digestEnabled,
            "updatedAt", now
        )));

        if (updated == 0) {
            String insertSql = """
                INSERT INTO notification_preferences
                    (user_id, favorite_store_push_enabled, digest_enabled, created_at, updated_at)
                VALUES
                    (:userId, :favoriteStorePushEnabled, :digestEnabled, :createdAt, :updatedAt)
                """;

            jdbc.update(insertSql, new MapSqlParameterSource(Map.of(
                "userId", userId,
                "favoriteStorePushEnabled", favoriteStorePushEnabled,
                "digestEnabled", digestEnabled,
                "createdAt", now,
                "updatedAt", now
            )));
        }

        return new NotificationPreferencesSnapshot(userId, favoriteStorePushEnabled, digestEnabled);
    }

    @Override
    public List<Long> findFavoriteStoreNotificationRecipients(Long storeId) {
        String sql = """
            SELECT DISTINCT fs.user_id
            FROM favorite_stores fs
            JOIN device_tokens dt
              ON dt.user_id = fs.user_id
             AND dt.is_active = true
            LEFT JOIN notification_preferences np
              ON np.user_id = fs.user_id
            WHERE fs.store_id = :storeId
              AND COALESCE(np.favorite_store_push_enabled, true) = true
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("storeId", storeId),
            (rs, rowNum) -> rs.getLong("user_id")
        );
    }

    @Override
    public List<Long> findDigestRecipients(int limit) {
        String sql = """
            SELECT DISTINCT dt.user_id
            FROM device_tokens dt
            LEFT JOIN notification_preferences np
              ON np.user_id = dt.user_id
            WHERE dt.is_active = true
              AND COALESCE(np.digest_enabled, true) = true
            ORDER BY dt.user_id
            LIMIT :limit
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("limit", limit),
            (rs, rowNum) -> rs.getLong("user_id")
        );
    }

    @Override
    public List<FavoriteStoreDetailView> findFavoriteStores(Long userId) {
        String sql = """
            SELECT fs.store_id, s.display_name, s.category, s.city, s.district, fs.created_at
            FROM favorite_stores fs
            JOIN stores s ON s.id = fs.store_id
            WHERE fs.user_id = :userId
            ORDER BY fs.created_at DESC
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("userId", userId),
            (rs, rowNum) -> new FavoriteStoreDetailView(
                rs.getLong("store_id"),
                rs.getString("display_name"),
                rs.getString("category"),
                rs.getString("city"),
                rs.getString("district"),
                rs.getObject("created_at", OffsetDateTime.class)
            )
        );
    }

    @Override
    public void enqueueNotificationJob(String type, String status, String payload, OffsetDateTime scheduledAt, OffsetDateTime createdAt) {
        String sql = """
            INSERT INTO notification_jobs(type, status, payload, scheduled_at, created_at)
            VALUES (:type, :status, :payload, :scheduledAt, :createdAt)
            """;

        jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "type", type,
            "status", status,
            "payload", payload,
            "scheduledAt", scheduledAt,
            "createdAt", createdAt
        )));
    }
}
