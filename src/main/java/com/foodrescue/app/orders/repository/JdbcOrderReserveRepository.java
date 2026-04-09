package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOrderReserveRepository implements OrderReserveRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final SimpleJdbcInsert orderInsert;
    private final SimpleJdbcInsert orderEventInsert;

    public JdbcOrderReserveRepository(NamedParameterJdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.orderInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("orders")
            .usingGeneratedKeyColumns("id");
        this.orderEventInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("order_events")
            .usingGeneratedKeyColumns("id");
    }

    @Override
    public long countRecentNoShowEvents(Long customerUserId, OffsetDateTime windowStart) {
        String sql = """
            SELECT COUNT(*)
            FROM order_events oe
            JOIN orders o ON o.id = oe.order_id
            WHERE o.customer_user_id = :customerUserId
              AND oe.to_status = 'EXPIRED'
              AND oe.reason = 'NO_SHOW_TIMEOUT'
              AND oe.created_at >= :windowStart
            """;

        Long count = jdbc.queryForObject(sql, new MapSqlParameterSource(Map.of(
            "customerUserId", customerUserId,
            "windowStart", windowStart
        )), Long.class);

        return count == null ? 0L : count;
    }

    @Override
    public OffsetDateTime findLatestNoShowEventAt(Long customerUserId) {
        String sql = """
            SELECT MAX(oe.created_at)
            FROM order_events oe
            JOIN orders o ON o.id = oe.order_id
            WHERE o.customer_user_id = :customerUserId
              AND oe.to_status = 'EXPIRED'
              AND oe.reason = 'NO_SHOW_TIMEOUT'
            """;

        return jdbc.queryForObject(sql, new MapSqlParameterSource("customerUserId", customerUserId), OffsetDateTime.class);
    }

    @Override
    public NoShowPenaltySnapshot findNoShowPenaltySnapshot(Long customerUserId, OffsetDateTime windowStart) {
        String sql = """
            SELECT COUNT(*) AS cnt, MAX(oe.created_at) AS latest_at
            FROM order_events oe
            JOIN orders o ON o.id = oe.order_id
            WHERE o.customer_user_id = :customerUserId
              AND oe.to_status = 'EXPIRED'
              AND oe.reason = 'NO_SHOW_TIMEOUT'
              AND oe.created_at >= :windowStart
            """;

        return jdbc.queryForObject(sql, new MapSqlParameterSource(Map.of(
            "customerUserId", customerUserId,
            "windowStart", windowStart
        )), (rs, rowNum) -> new NoShowPenaltySnapshot(
            rs.getLong("cnt"),
            rs.getObject("latest_at") != null ? rs.getObject("latest_at", OffsetDateTime.class) : null
        ));
    }

    @Override
    public Optional<ReservedOrderSnapshot> findSuccessfulReserveByIdempotencyKey(String idempotencyKey) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              o.customer_user_id,
              o.status,
              o.unit_price,
              o.currency,
              o.reserve_expires_at
            FROM order_reserve_requests rr
            JOIN orders o ON o.id = rr.order_id
            WHERE rr.idempotency_key = :idempotencyKey
              AND rr.status = 'SUCCESS'
            """;

        List<ReservedOrderSnapshot> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("idempotencyKey", idempotencyKey),
            (rs, rowNum) -> new ReservedOrderSnapshot(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                rs.getLong("customer_user_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("unit_price"),
                rs.getString("currency"),
                rs.getObject("reserve_expires_at", OffsetDateTime.class)
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public boolean createReserveRequest(String idempotencyKey, Long customerUserId, Long batchId) {
        String sql = """
            INSERT INTO order_reserve_requests
                (idempotency_key, customer_user_id, batch_id, status, created_at, updated_at)
            VALUES
                (:idempotencyKey, :customerUserId, :batchId, 'IN_PROGRESS', :now, :now)
            """;

        try {
            int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
                "idempotencyKey", idempotencyKey,
                "customerUserId", customerUserId,
                "batchId", batchId,
                "now", OffsetDateTime.now()
            )));
            return updated == 1;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    @Override
    public boolean existsActiveOrderForCustomerAndBatch(Long customerUserId, Long batchId) {
        String sql = """
            SELECT EXISTS (
                SELECT 1
                FROM orders
                WHERE customer_user_id = :customerUserId
                  AND batch_id = :batchId
                  AND status IN ('PAYMENT_PENDING', 'PAID_RESERVED')
            )
            """;
        Boolean exists = jdbc.queryForObject(sql, new MapSqlParameterSource(Map.of(
            "customerUserId", customerUserId,
            "batchId", batchId
        )), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean batchExists(Long batchId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM surprise_bag_batches WHERE id = :batchId)";
        Boolean exists = jdbc.queryForObject(sql, new MapSqlParameterSource("batchId", batchId), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean tryReserveStock(Long batchId, OffsetDateTime now) {
        String sql = """
            UPDATE surprise_bag_batches
            SET reserved_qty = reserved_qty + 1,
                status = CASE
                    WHEN (stock_total - (reserved_qty + 1) - redeemed_qty - cancelled_qty) <= 0 THEN 'SOLD_OUT'
                    ELSE status
                END
            WHERE id = :batchId
              AND status = 'PUBLISHED'
              AND sale_end_at > :now
              AND (stock_total - reserved_qty - redeemed_qty - cancelled_qty) >= 1
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "batchId", batchId,
            "now", now
        )));
        return updated == 1;
    }

    @Override
    public Optional<BatchPricingSnapshot> findBatchPricing(Long batchId) {
        String sql = """
            SELECT id, sale_price, currency
            FROM surprise_bag_batches
            WHERE id = :batchId
            """;

        List<BatchPricingSnapshot> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("batchId", batchId),
            (rs, rowNum) -> new BatchPricingSnapshot(
                rs.getLong("id"),
                rs.getBigDecimal("sale_price"),
                rs.getString("currency")
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public Long insertOrder(Long batchId,
                            Long customerUserId,
                            OrderStatus status,
                            BigDecimal unitPrice,
                            String currency,
                            OffsetDateTime reserveExpiresAt,
                            String pickupCode) {
        Number key = orderInsert.executeAndReturnKey(new MapSqlParameterSource(Map.of(
            "batch_id", batchId,
            "customer_user_id", customerUserId,
            "status", status.name(),
            "unit_price", unitPrice,
            "currency", currency,
            "reserve_expires_at", Timestamp.from(reserveExpiresAt.toInstant()),
            "pickup_code", pickupCode,
            "refund_status", "NONE",
            "created_at", Timestamp.from(OffsetDateTime.now().toInstant())
        )));

        return key.longValue();
    }

    @Override
    public void linkReserveRequestToOrder(String idempotencyKey, Long orderId) {
        String sql = """
            UPDATE order_reserve_requests
            SET status = 'SUCCESS', order_id = :orderId, updated_at = :now
            WHERE idempotency_key = :idempotencyKey
            """;

        jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "idempotencyKey", idempotencyKey,
            "orderId", orderId,
            "now", OffsetDateTime.now()
        )));
    }

    @Override
    public void insertOrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, String reason, Long actorUserId) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("order_id", orderId);
        params.addValue("from_status", fromStatus == null ? null : fromStatus.name());
        params.addValue("to_status", toStatus.name());
        params.addValue("reason", reason);
        params.addValue("actor_user_id", actorUserId);
        params.addValue("created_at", Timestamp.from(OffsetDateTime.now().toInstant()));

        orderEventInsert.execute(params);
    }

    @Override
    public List<ExpiredPendingOrder> findExpiredPendingOrders(OffsetDateTime now, int limit) {
        String sql = """
            SELECT id, batch_id
            FROM orders
            WHERE status = 'PAYMENT_PENDING'
              AND reserve_expires_at <= :now
            ORDER BY reserve_expires_at ASC
            LIMIT :limit
            """;

        return jdbc.query(sql, new MapSqlParameterSource(Map.of(
            "now", now,
            "limit", limit
        )), (rs, rowNum) -> new ExpiredPendingOrder(rs.getLong("id"), rs.getLong("batch_id")));
    }

    @Override
    public boolean markOrderExpired(Long orderId, OffsetDateTime now) {
        String sql = """
            UPDATE orders
            SET status = 'EXPIRED', cancelled_at = :now
            WHERE id = :orderId
              AND status = 'PAYMENT_PENDING'
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "now", now
        )));
        return updated == 1;
    }

    @Override
    public void releaseReservedStock(Long batchId) {
        String sql = """
            UPDATE surprise_bag_batches
            SET reserved_qty = CASE
                WHEN reserved_qty > 0 THEN reserved_qty - 1
                ELSE 0
            END,
            status = CASE
                WHEN status = 'SOLD_OUT' AND (stock_total - (CASE WHEN reserved_qty > 0 THEN reserved_qty - 1 ELSE 0 END) - redeemed_qty - cancelled_qty) > 0 THEN 'PUBLISHED'
                ELSE status
            END
            WHERE id = :batchId
            """;
        jdbc.update(sql, new MapSqlParameterSource("batchId", batchId));
    }
}
