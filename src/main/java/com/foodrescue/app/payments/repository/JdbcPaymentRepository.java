package com.foodrescue.app.payments.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPaymentRepository implements PaymentRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final SimpleJdbcInsert paymentAttemptInsert;
    private final SimpleJdbcInsert orderEventInsert;

    public JdbcPaymentRepository(NamedParameterJdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.paymentAttemptInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("payment_attempts")
            .usingGeneratedKeyColumns("id");
        this.orderEventInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("order_events")
            .usingGeneratedKeyColumns("id");
    }

    @Override
    public Optional<OrderPaymentSnapshot> findOrderSnapshot(Long orderId) {
        String sql = """
            SELECT
              id,
              batch_id,
              customer_user_id,
              status,
              unit_price,
              currency,
              reserve_expires_at
            FROM orders
            WHERE id = :orderId
            """;

        List<OrderPaymentSnapshot> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("orderId", orderId),
            (rs, rowNum) -> new OrderPaymentSnapshot(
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
    public Optional<OrderPaymentSnapshot> findOrderSnapshotForUpdate(Long orderId) {
        String sql = """
            SELECT
              id,
              batch_id,
              customer_user_id,
              status,
              unit_price,
              currency,
              reserve_expires_at
            FROM orders
            WHERE id = :orderId
            FOR UPDATE
            """;

        List<OrderPaymentSnapshot> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("orderId", orderId),
            (rs, rowNum) -> new OrderPaymentSnapshot(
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
    public Optional<PaymentAttemptSnapshot> findAttemptByIdempotencyKey(String idempotencyKey) {
        String sql = """
            SELECT
              id,
              order_id,
              provider,
              provider_reference,
              idempotency_key,
              status,
              amount,
              currency,
              created_at,
              finalized_at
            FROM payment_attempts
            WHERE idempotency_key = :idempotencyKey
            """;

        List<PaymentAttemptSnapshot> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("idempotencyKey", idempotencyKey),
            (rs, rowNum) -> new PaymentAttemptSnapshot(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getString("provider"),
                rs.getString("provider_reference"),
                rs.getString("idempotency_key"),
                PaymentAttemptStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("amount"),
                rs.getString("currency"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("finalized_at", OffsetDateTime.class)
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public Long insertPaymentAttempt(Long orderId,
                                     String provider,
                                     String idempotencyKey,
                                     PaymentAttemptStatus status,
                                     BigDecimal amount,
                                     String currency,
                                     OffsetDateTime createdAt) {
        Number key = paymentAttemptInsert.executeAndReturnKey(new MapSqlParameterSource(Map.of(
            "order_id", orderId,
            "provider", provider,
            "idempotency_key", idempotencyKey,
            "status", status.name(),
            "amount", amount,
            "currency", currency,
            "created_at", Timestamp.from(createdAt.toInstant())
        )));
        return key.longValue();
    }

    @Override
    public boolean finalizeAttempt(Long paymentAttemptId,
                                   PaymentAttemptStatus targetStatus,
                                   String providerReference,
                                   String rawCallbackPayload,
                                   OffsetDateTime finalizedAt) {
        String sql = """
            UPDATE payment_attempts
            SET status = :status,
                provider_reference = COALESCE(provider_reference, :providerReference),
                raw_callback_payload = :rawCallbackPayload,
                finalized_at = :finalizedAt
            WHERE id = :paymentAttemptId
              AND status = 'INITIATED'
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "paymentAttemptId", paymentAttemptId,
            "status", targetStatus.name(),
            "providerReference", providerReference,
            "rawCallbackPayload", rawCallbackPayload,
            "finalizedAt", finalizedAt
        )));

        return updated == 1;
    }

    @Override
    public boolean markOrderAsPaidReserved(Long orderId) {
        String sql = """
            UPDATE orders
            SET status = 'PAID_RESERVED'
            WHERE id = :orderId
              AND status = 'PAYMENT_PENDING'
            """;
        int updated = jdbc.update(sql, new MapSqlParameterSource("orderId", orderId));
        return updated == 1;
    }

    @Override
    public boolean cancelOrderForFailedPayment(Long orderId, OffsetDateTime cancelledAt) {
        String sql = """
            UPDATE orders
            SET status = 'CANCELLED',
                cancelled_at = :cancelledAt
            WHERE id = :orderId
              AND status = 'PAYMENT_PENDING'
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "cancelledAt", cancelledAt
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

    @Override
    public void insertOrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, String reason) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("order_id", orderId);
        params.addValue("from_status", fromStatus == null ? null : fromStatus.name());
        params.addValue("to_status", toStatus.name());
        params.addValue("reason", reason);
        params.addValue("actor_user_id", null);
        params.addValue("created_at", Timestamp.from(OffsetDateTime.now().toInstant()));
        orderEventInsert.execute(params);
    }

    @Override
    public Optional<OrderStatus> findOrderStatus(Long orderId) {
        String sql = "SELECT status FROM orders WHERE id = :orderId";
        List<String> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("orderId", orderId),
            (rs, rowNum) -> rs.getString("status")
        );

        return rows.stream().findFirst().map(OrderStatus::valueOf);
    }

    @Override
    public List<PaymentWebhookRecordSnapshot> findLatestWebhookRecords(int limit) {
        String sql = """
            SELECT
              id,
              order_id,
              provider,
              provider_reference,
              idempotency_key,
              status,
              raw_callback_payload,
              created_at,
              finalized_at
            FROM payment_attempts
            ORDER BY COALESCE(finalized_at, created_at) DESC, id DESC
            LIMIT :limit
            """;

        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new PaymentWebhookRecordSnapshot(
            rs.getLong("id"),
            rs.getLong("order_id"),
            rs.getString("provider"),
            rs.getString("provider_reference"),
            rs.getString("idempotency_key"),
            PaymentAttemptStatus.valueOf(rs.getString("status")),
            rs.getString("raw_callback_payload"),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getObject("finalized_at", OffsetDateTime.class)
        ));
    }
}
