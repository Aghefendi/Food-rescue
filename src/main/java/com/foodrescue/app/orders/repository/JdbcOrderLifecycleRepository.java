package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOrderLifecycleRepository implements OrderLifecycleRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final SimpleJdbcInsert orderEventInsert;

    public JdbcOrderLifecycleRepository(NamedParameterJdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.orderEventInsert = new SimpleJdbcInsert(dataSource)
            .withTableName("order_events")
            .usingGeneratedKeyColumns("id");
    }

    @Override
    public List<ActiveOrderView> findActiveOrdersByCustomer(Long customerUserId) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              b.store_id,
              o.status,
              o.unit_price,
              o.currency,
              b.pickup_start_at,
              b.pickup_end_at,
              o.pickup_code
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE o.customer_user_id = :customerUserId
              AND o.status = 'PAID_RESERVED'
            ORDER BY b.pickup_start_at ASC, o.created_at ASC
            """;

        return jdbc.query(sql, new MapSqlParameterSource("customerUserId", customerUserId),
            (rs, rowNum) -> new ActiveOrderView(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                rs.getLong("store_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("unit_price"),
                rs.getString("currency"),
                rs.getObject("pickup_start_at", OffsetDateTime.class),
                rs.getObject("pickup_end_at", OffsetDateTime.class),
                rs.getString("pickup_code")
            )
        );
    }

    @Override
    public List<OrderHistoryView> findHistoryOrdersByCustomer(Long customerUserId) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              b.store_id,
              o.status,
              o.unit_price,
              o.currency,
              o.created_at,
              o.redeemed_at,
              o.cancelled_at
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE o.customer_user_id = :customerUserId
              AND o.status IN (:historyStatuses)
            ORDER BY o.created_at DESC
            """;

        return jdbc.query(sql, new MapSqlParameterSource(Map.of(
            "customerUserId", customerUserId,
            "historyStatuses", List.of(
                OrderStatus.REDEEMED.name(),
                OrderStatus.EXPIRED.name(),
                OrderStatus.CANCELLED.name(),
                OrderStatus.REFUNDED.name()
            )
        )), (rs, rowNum) -> new OrderHistoryView(
            rs.getLong("id"),
            rs.getLong("batch_id"),
            rs.getLong("store_id"),
            OrderStatus.valueOf(rs.getString("status")),
            rs.getBigDecimal("unit_price"),
            rs.getString("currency"),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getObject("redeemed_at", OffsetDateTime.class),
            rs.getObject("cancelled_at", OffsetDateTime.class)
        ));
    }

    @Override
    public List<MerchantOrderView> findMerchantOrders(Long storeId) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              b.store_id,
              o.customer_user_id,
              o.status,
              o.unit_price,
              o.currency,
              b.pickup_start_at,
              b.pickup_end_at,
              o.created_at,
              o.redeemed_at
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE b.store_id = :storeId
              AND o.status IN (:merchantStatuses)
            ORDER BY o.created_at DESC
            """;

        return jdbc.query(sql, new MapSqlParameterSource(Map.of(
            "storeId", storeId,
            "merchantStatuses", List.of(
                OrderStatus.PAID_RESERVED.name(),
                OrderStatus.REDEEMED.name(),
                OrderStatus.EXPIRED.name(),
                OrderStatus.CANCELLED.name()
            )
        )), (rs, rowNum) -> new MerchantOrderView(
            rs.getLong("id"),
            rs.getLong("batch_id"),
            rs.getLong("store_id"),
            rs.getLong("customer_user_id"),
            OrderStatus.valueOf(rs.getString("status")),
            rs.getBigDecimal("unit_price"),
            rs.getString("currency"),
            rs.getObject("pickup_start_at", OffsetDateTime.class),
            rs.getObject("pickup_end_at", OffsetDateTime.class),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getObject("redeemed_at", OffsetDateTime.class)
        ));
    }

    @Override
    public List<MerchantDailySalesSummaryView> findDailySalesSummary(Long storeId, LocalDate fromDate, LocalDate toDate) {
                OffsetDateTime fromInclusive = fromDate.atStartOfDay().atOffset(ZoneOffset.UTC);
                OffsetDateTime toExclusive = toDate.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);

        String sql = """
            SELECT
                            (o.created_at AT TIME ZONE 'UTC')::DATE AS summary_date,
              COUNT(*) AS total_orders,
              SUM(CASE WHEN o.status = 'REDEEMED' THEN 1 ELSE 0 END) AS redeemed_orders,
              SUM(CASE WHEN o.status IN ('CANCELLED', 'EXPIRED') THEN 1 ELSE 0 END) AS cancelled_or_expired_orders,
              SUM(CASE WHEN o.status = 'REFUNDED' THEN 1 ELSE 0 END) AS refunded_orders,
              COALESCE(SUM(CASE WHEN o.status IN ('PAID_RESERVED', 'REDEEMED') THEN o.unit_price ELSE 0 END), 0) AS gross_revenue,
              COALESCE(SUM(CASE WHEN o.status = 'REFUNDED' THEN o.unit_price ELSE 0 END), 0) AS refunded_revenue
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE b.store_id = :storeId
                            AND o.created_at >= :fromInclusive
                            AND o.created_at < :toExclusive
                        GROUP BY (o.created_at AT TIME ZONE 'UTC')::DATE
            ORDER BY summary_date DESC
            """;

        return jdbc.query(sql, new MapSqlParameterSource(Map.of(
            "storeId", storeId,
                        "fromInclusive", fromInclusive,
                        "toExclusive", toExclusive
        )), (rs, rowNum) -> new MerchantDailySalesSummaryView(
            rs.getObject("summary_date", LocalDate.class),
            rs.getLong("total_orders"),
            rs.getLong("redeemed_orders"),
            rs.getLong("cancelled_or_expired_orders"),
            rs.getLong("refunded_orders"),
            rs.getBigDecimal("gross_revenue"),
            rs.getBigDecimal("refunded_revenue")
        ));
    }

    @Override
    public Optional<RedeemCandidate> findRedeemCandidate(Long orderId) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              b.store_id,
              o.status,
              o.pickup_code,
              b.pickup_start_at,
              b.pickup_end_at
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE o.id = :orderId
            """;

        List<RedeemCandidate> rows = jdbc.query(sql, new MapSqlParameterSource("orderId", orderId),
            (rs, rowNum) -> new RedeemCandidate(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                rs.getLong("store_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getString("pickup_code"),
                rs.getObject("pickup_start_at", OffsetDateTime.class),
                rs.getObject("pickup_end_at", OffsetDateTime.class)
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public Optional<CustomerCancelCandidate> findCustomerCancelCandidate(Long orderId, Long customerUserId) {
        String sql = """
            SELECT
              o.id,
              o.batch_id,
              o.status,
                            b.pickup_start_at,
                            o.cancelled_at
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE o.id = :orderId
              AND o.customer_user_id = :customerUserId
            """;

        List<CustomerCancelCandidate> rows = jdbc.query(
            sql,
            new MapSqlParameterSource(Map.of(
                "orderId", orderId,
                "customerUserId", customerUserId
            )),
            (rs, rowNum) -> new CustomerCancelCandidate(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getObject("pickup_start_at", OffsetDateTime.class),
                rs.getObject("cancelled_at", OffsetDateTime.class)
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public Optional<RefundCandidate> findRefundCandidate(Long orderId) {
        String sql = """
            SELECT
              id,
              batch_id,
              status,
              refund_status
            FROM orders
            WHERE id = :orderId
            """;

        List<RefundCandidate> rows = jdbc.query(
            sql,
            new MapSqlParameterSource("orderId", orderId),
            (rs, rowNum) -> new RefundCandidate(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getString("refund_status")
            )
        );

        return rows.stream().findFirst();
    }

    @Override
    public boolean cancelOrderByCustomer(Long orderId, OffsetDateTime cancelledAt) {
        String sql = """
            UPDATE orders o
            SET status = 'CANCELLED',
                cancelled_at = :cancelledAt
            FROM surprise_bag_batches b
            WHERE o.batch_id = b.id
              AND o.id = :orderId
              AND o.status = 'PAID_RESERVED'
              AND b.pickup_start_at > :cancelledAt
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "cancelledAt", cancelledAt
        )));

        return updated == 1;
    }

    @Override
    public boolean redeemOrder(Long orderId, String pickupCode, OffsetDateTime redeemedAt) {
        String sql = """
            UPDATE orders
            SET status = 'REDEEMED',
                redeemed_at = :redeemedAt
            WHERE id = :orderId
              AND status = 'PAID_RESERVED'
              AND pickup_code = :pickupCode
              AND redeemed_at IS NULL
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "pickupCode", pickupCode,
            "redeemedAt", redeemedAt
        )));
        return updated == 1;
    }

    @Override
    public boolean markOrderRefunded(Long orderId, OffsetDateTime refundedAt) {
        String sql = """
            UPDATE orders
            SET status = 'REFUNDED',
                refund_status = 'REFUNDED',
                cancelled_at = COALESCE(cancelled_at, :refundedAt)
            WHERE id = :orderId
              AND status IN ('PAID_RESERVED', 'REDEEMED', 'EXPIRED', 'CANCELLED')
              AND refund_status <> 'REFUNDED'
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "refundedAt", refundedAt
        )));
        return updated == 1;
    }

    @Override
    public void markBatchAsRefundedFromReserve(Long batchId) {
        String sql = """
            UPDATE surprise_bag_batches
            SET reserved_qty = CASE
                WHEN reserved_qty > 0 THEN reserved_qty - 1
                ELSE 0
            END,
                cancelled_qty = cancelled_qty + 1
            WHERE id = :batchId
            """;
        jdbc.update(sql, new MapSqlParameterSource("batchId", batchId));
    }

    @Override
    public void markBatchAsRedeemed(Long batchId) {
        String sql = """
            UPDATE surprise_bag_batches
            SET reserved_qty = CASE
                WHEN reserved_qty > 0 THEN reserved_qty - 1
                ELSE 0
            END,
                redeemed_qty = redeemed_qty + 1
            WHERE id = :batchId
            """;
        jdbc.update(sql, new MapSqlParameterSource("batchId", batchId));
    }

    @Override
    public List<NoShowOrder> findNoShowCandidates(OffsetDateTime graceBoundary, int limit) {
        String sql = """
            SELECT o.id, o.batch_id
            FROM orders o
            JOIN surprise_bag_batches b ON b.id = o.batch_id
            WHERE o.status = 'PAID_RESERVED'
              AND b.pickup_end_at <= :graceBoundary
            ORDER BY b.pickup_end_at ASC
            LIMIT :limit
            """;

        return jdbc.query(sql, new MapSqlParameterSource(Map.of(
            "graceBoundary", graceBoundary,
            "limit", limit
        )), (rs, rowNum) -> new NoShowOrder(rs.getLong("id"), rs.getLong("batch_id")));
    }

    @Override
    public boolean markOrderNoShow(Long orderId, OffsetDateTime now) {
        String sql = """
            UPDATE orders
            SET status = 'EXPIRED',
                cancelled_at = :now
            WHERE id = :orderId
              AND status = 'PAID_RESERVED'
            """;

        int updated = jdbc.update(sql, new MapSqlParameterSource(Map.of(
            "orderId", orderId,
            "now", now
        )));

        return updated == 1;
    }

    @Override
    public void markBatchAsNoShow(Long batchId) {
        String sql = """
            UPDATE surprise_bag_batches
            SET reserved_qty = CASE
                WHEN reserved_qty > 0 THEN reserved_qty - 1
                ELSE 0
            END,
                cancelled_qty = cancelled_qty + 1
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
}
