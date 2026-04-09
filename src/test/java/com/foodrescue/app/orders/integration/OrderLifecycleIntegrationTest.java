package com.foodrescue.app.orders.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ActiveOrderResponse;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.dto.MerchantDailySalesSummaryResponse;
import com.foodrescue.app.orders.dto.RedeemOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.orders.service.RedeemOrderCommand;
import com.foodrescue.app.shared.exception.ConflictException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class OrderLifecycleIntegrationTest {

    private static final long TEST_STORE_ID = 3201L;
    private static final AtomicLong TEST_ID_SEQUENCE = new AtomicLong(10000L);
    private static final long TEST_CUSTOMER_ID = 3301L;

    private long testBatchId;
    private long testOrderId;

    @Autowired
    private OrderLifecycleService orderLifecycleService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        createOrderTablesIfNeeded();
        testBatchId = TEST_ID_SEQUENCE.incrementAndGet();
        testOrderId = TEST_ID_SEQUENCE.incrementAndGet();

        safeDelete("order_events");
        safeDelete("orders");
        safeDelete("surprise_bag_batches");
        safeDelete("store_pickup_slots");
        safeDelete("merchant_members");
        safeDelete("stores");

        jdbcTemplate.update("""
            INSERT INTO stores (
                id, legal_name, display_name, category, phone, address_line,
                district, city, merchant_status, pickup_policy_text, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            TEST_STORE_ID,
            "Lezzet Duragi Ltd.",
            "Lezzet Duragi",
            "RESTAURANT",
            "+100551234500",
            "Ataturk Bulvari 10",
            "Seyhan",
            "Adana",
            "ACTIVE",
            "Pickup penceresi kapanisindan 30 dk sonrasina kadar tolerans vardir.",
            OffsetDateTime.now()
        );

        OffsetDateTime pickupStart = OffsetDateTime.now().minusMinutes(30);
        OffsetDateTime pickupEnd = OffsetDateTime.now().plusMinutes(60);

        jdbcTemplate.update("""
            INSERT INTO surprise_bag_batches (
                id, store_id, title, description, estimated_retail_value, sale_price,
                currency, stock_total, reserved_qty, redeemed_qty, cancelled_qty,
                pickup_start_at, pickup_end_at, sale_end_at, status,
                food_safety_disclaimer, allergen_note, created_by, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            testBatchId,
            TEST_STORE_ID,
            "Aksam Paketi",
            "Gun sonu surpriz",
            220.00,
            89.90,
            "TRY",
            3,
            1,
            0,
            0,
            pickupStart,
            pickupEnd,
            OffsetDateTime.now().plusMinutes(10),
            "PUBLISHED",
            "Alerjen bilgilerini gorevliden isteyin.",
            "Gluten icerebilir",
            901L,
            OffsetDateTime.now()
        );

        jdbcTemplate.update("""
            INSERT INTO orders (
                id, batch_id, customer_user_id, status, unit_price, currency,
                reserve_expires_at, pickup_code, refund_status, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            testOrderId,
            testBatchId,
            TEST_CUSTOMER_ID,
            "PAID_RESERVED",
            89.90,
            "TRY",
            OffsetDateTime.now().plusMinutes(10),
            "123456",
            "NONE",
            OffsetDateTime.now().minusMinutes(20)
        );
    }

    @Test
    void shouldRedeemWithPickupCodeAndPreventReuse() {
        RedeemOrderResponse redeemed = orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, "123456", null)
        );

        String statusAfterRedeem = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            testOrderId
        );
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            testBatchId
        );
        Integer redeemedQty = jdbcTemplate.queryForObject(
            "SELECT redeemed_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            testBatchId
        );

        assertThat(redeemed.status()).isEqualTo(OrderStatus.REDEEMED);
        assertThat(statusAfterRedeem).isEqualTo("REDEEMED");
        assertThat(reservedQty).isEqualTo(0);
        assertThat(redeemedQty).isEqualTo(1);

        assertThatThrownBy(() -> orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, "123456", null)
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("not redeemable");
    }

    @Test
    void shouldRedeemWithQrTokenFromActiveOrders() {
        List<ActiveOrderResponse> activeOrders = orderLifecycleService.getActiveOrders(TEST_CUSTOMER_ID);
        assertThat(activeOrders).hasSize(1);

        String qrToken = activeOrders.get(0).pickupQrToken();
        RedeemOrderResponse redeemed = orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, null, qrToken)
        );

        assertThat(redeemed.status()).isEqualTo(OrderStatus.REDEEMED);
    }

    @Test
    void shouldRejectRedeemForWrongStore() {
        assertThatThrownBy(() -> orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(9999L, "123456", null)
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("does not belong to store");
    }

    @Test
    void shouldLockRedeemAfterRepeatedInvalidPickupCodeAttempts() {
        assertThatThrownBy(() -> orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, "000000", null)
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup credential");

        assertThatThrownBy(() -> orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, "000001", null)
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup credential");

        assertThatThrownBy(() -> orderLifecycleService.redeem(
            testOrderId,
            new RedeemOrderCommand(TEST_STORE_ID, "000002", null)
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Too many invalid pickup attempts");

        String statusAfterAttempts = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            testOrderId
        );
        assertThat(statusAfterAttempts).isEqualTo("PAID_RESERVED");
    }

    @Test
    void shouldRefundPaidReservedOrderAndUpdateBatchCounters() {
        orderLifecycleService.refund(testOrderId, "ADMIN_SUPPORT_REFUND");

        String status = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            testOrderId
        );
        String refundStatus = jdbcTemplate.queryForObject(
            "SELECT refund_status FROM orders WHERE id = ?",
            String.class,
            testOrderId
        );
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            testBatchId
        );
        Integer cancelledQty = jdbcTemplate.queryForObject(
            "SELECT cancelled_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            testBatchId
        );

        assertThat(status).isEqualTo("REFUNDED");
        assertThat(refundStatus).isEqualTo("REFUNDED");
        assertThat(reservedQty).isEqualTo(0);
        assertThat(cancelledQty).isEqualTo(1);
    }

    @Test
    void shouldCancelPaidReservedOrderBeforePickupStart() {
        long cancellableBatchId = TEST_ID_SEQUENCE.incrementAndGet();
        long cancellableOrderId = TEST_ID_SEQUENCE.incrementAndGet();
        OffsetDateTime pickupStart = OffsetDateTime.now().plusHours(1);
        OffsetDateTime pickupEnd = OffsetDateTime.now().plusHours(2);

        jdbcTemplate.update("""
            INSERT INTO surprise_bag_batches (
                id, store_id, title, description, estimated_retail_value, sale_price,
                currency, stock_total, reserved_qty, redeemed_qty, cancelled_qty,
                pickup_start_at, pickup_end_at, sale_end_at, status,
                food_safety_disclaimer, allergen_note, created_by, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            cancellableBatchId,
            TEST_STORE_ID,
            "Iptal Edilebilir Paket",
            "Pickup baslamadan iptal testi",
            190.00,
            79.90,
            "TRY",
            2,
            1,
            0,
            0,
            pickupStart,
            pickupEnd,
            OffsetDateTime.now().plusMinutes(30),
            "PUBLISHED",
            "Alerjen bilgilerini gorevliden isteyin.",
            "Gluten",
            901L,
            OffsetDateTime.now()
        );

        jdbcTemplate.update("""
            INSERT INTO orders (
                id, batch_id, customer_user_id, status, unit_price, currency,
                reserve_expires_at, pickup_code, refund_status, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            cancellableOrderId,
            cancellableBatchId,
            TEST_CUSTOMER_ID,
            "PAID_RESERVED",
            79.90,
            "TRY",
            OffsetDateTime.now().plusMinutes(10),
            "654321",
            "NONE",
            OffsetDateTime.now().minusMinutes(5)
        );

        CancelOrderResponse response = orderLifecycleService.cancelOrder(cancellableOrderId, TEST_CUSTOMER_ID);
        CancelOrderResponse repeatedResponse = orderLifecycleService.cancelOrder(cancellableOrderId, TEST_CUSTOMER_ID);

        String status = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            cancellableOrderId
        );
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            cancellableBatchId
        );
        Integer cancelledQty = jdbcTemplate.queryForObject(
            "SELECT cancelled_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            cancellableBatchId
        );
        Integer cancelledEvents = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM order_events WHERE order_id = ? AND to_status = 'CANCELLED' AND reason = 'CUSTOMER_CANCELLED'",
            Integer.class,
            cancellableOrderId
        );

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(status).isEqualTo("CANCELLED");
        assertThat(reservedQty).isEqualTo(0);
        assertThat(cancelledQty).isEqualTo(1);
        assertThat(cancelledEvents).isEqualTo(1);
        assertThat(repeatedResponse.previousStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(repeatedResponse.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(repeatedResponse.cancelledAt()).isNotNull();
    }

    @Test
    void shouldRejectCancelAfterPickupStarts() {
        assertThatThrownBy(() -> orderLifecycleService.cancelOrder(testOrderId, TEST_CUSTOMER_ID))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("after pickup window starts");
    }

    @Test
    void shouldReturnDailySalesSummaryForMerchant() {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime yesterday = now.minusDays(1);

        insertSummaryOrder(TEST_ID_SEQUENCE.incrementAndGet(), OrderStatus.REDEEMED, 50.00, yesterday.minusHours(1), "NONE");
        insertSummaryOrder(TEST_ID_SEQUENCE.incrementAndGet(), OrderStatus.CANCELLED, 40.00, yesterday.minusHours(2), "NONE");
        insertSummaryOrder(TEST_ID_SEQUENCE.incrementAndGet(), OrderStatus.REFUNDED, 30.00, now.minusHours(1), "REFUNDED");

        List<MerchantDailySalesSummaryResponse> summary = orderLifecycleService.getDailySalesSummary(
            TEST_STORE_ID,
            yesterday.toLocalDate(),
            now.toLocalDate()
        );

        MerchantDailySalesSummaryResponse yesterdaySummary = summary.stream()
            .filter(item -> item.summaryDate().equals(yesterday.toLocalDate()))
            .findFirst()
            .orElseThrow();

        assertThat(yesterdaySummary.totalOrders()).isEqualTo(2);
        assertThat(yesterdaySummary.redeemedOrders()).isEqualTo(1);
        assertThat(yesterdaySummary.cancelledOrExpiredOrders()).isEqualTo(1);
        assertThat(yesterdaySummary.refundedOrders()).isEqualTo(0);
        assertThat(yesterdaySummary.grossRevenue()).isEqualByComparingTo("50.00");
    }

    private void insertSummaryOrder(
        long orderId,
        OrderStatus status,
        double unitPrice,
        OffsetDateTime createdAt,
        String refundStatus
    ) {
        jdbcTemplate.update("""
            INSERT INTO orders (
                id, batch_id, customer_user_id, status, unit_price, currency,
                reserve_expires_at, pickup_code, refund_status, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            orderId,
            testBatchId,
            TEST_CUSTOMER_ID,
            status.name(),
            unitPrice,
            "TRY",
            createdAt.plusMinutes(10),
            String.format("%06d", orderId % 1_000_000),
            refundStatus,
            createdAt
        );
    }

    private void createOrderTablesIfNeeded() {
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS orders (
                id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                batch_id BIGINT NOT NULL,
                customer_user_id BIGINT NOT NULL,
                status VARCHAR(32) NOT NULL,
                unit_price NUMERIC(10,2) NOT NULL,
                currency VARCHAR(3) NOT NULL,
                reserve_expires_at TIMESTAMP WITH TIME ZONE,
                pickup_code VARCHAR(12) NOT NULL,
                pickup_qr_token_hash VARCHAR(255),
                redeemed_at TIMESTAMP WITH TIME ZONE,
                cancelled_at TIMESTAMP WITH TIME ZONE,
                refund_status VARCHAR(32) NOT NULL,
                created_at TIMESTAMP WITH TIME ZONE NOT NULL
            )
            """);

        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS order_events (
                id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                order_id BIGINT NOT NULL,
                from_status VARCHAR(32),
                to_status VARCHAR(32) NOT NULL,
                reason VARCHAR(255),
                actor_user_id BIGINT,
                created_at TIMESTAMP WITH TIME ZONE NOT NULL
            )
            """);
    }

    private void safeDelete(String tableName) {
        try {
            jdbcTemplate.execute("DELETE FROM " + tableName);
        } catch (DataAccessException ignored) {
            // Some tests create only a subset of tables. Cleanup should remain tolerant.
        }
    }
}
