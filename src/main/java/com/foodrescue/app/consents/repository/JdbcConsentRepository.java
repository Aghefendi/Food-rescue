package com.foodrescue.app.consents.repository;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcConsentRepository implements ConsentRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final SimpleJdbcInsert consentInsert;

    public JdbcConsentRepository(NamedParameterJdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.consentInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("consents")
            .usingGeneratedKeyColumns("id");
    }

    @Override
    public ConsentRecordSnapshot save(Long userId,
                                      String consentType,
                                      boolean granted,
                                      String legalTextVersion,
                                      OffsetDateTime grantedAt) {
        Number key = consentInsert.executeAndReturnKey(new MapSqlParameterSource(Map.of(
            "user_id", userId,
            "consent_type", consentType,
            "granted", granted,
            "legal_text_version", legalTextVersion,
            "granted_at", Timestamp.from(grantedAt.toInstant())
        )));

        return new ConsentRecordSnapshot(
            key.longValue(),
            userId,
            consentType,
            granted,
            legalTextVersion,
            grantedAt
        );
    }

    @Override
    public List<ConsentRecordSnapshot> findByUserId(Long userId) {
        String sql = """
            SELECT id, user_id, consent_type, granted, legal_text_version, granted_at
            FROM consents
            WHERE user_id = :userId
            ORDER BY granted_at DESC, id DESC
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("userId", userId),
            (rs, rowNum) -> new ConsentRecordSnapshot(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("consent_type"),
                rs.getBoolean("granted"),
                rs.getString("legal_text_version"),
                rs.getObject("granted_at", OffsetDateTime.class)
            )
        );
    }
}
