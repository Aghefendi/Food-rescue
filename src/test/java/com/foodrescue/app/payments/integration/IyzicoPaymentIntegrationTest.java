package com.foodrescue.app.payments.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.orders.service.ReserveOrderCommand;
import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import com.foodrescue.app.payments.dto.IyzicoCallbackResponse;
import com.foodrescue.app.payments.dto.PaymentInitResponse;
import com.foodrescue.app.payments.service.InitPaymentCommand;
import com.foodrescue.app.payments.service.IyzicoPaymentService;
import com.foodrescue.app.payments.service.IyzicoSignatureService;
import com.foodrescue.app.payments.service.ProcessPaymentCallbackCommand;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class IyzicoPaymentIntegrationTest {

    private static final long TEST_STORE_ID = 1301L;
    private static final long TEST_BATCH_ID = 1310L;
    private static final long TEST_CUSTOMER_ID = 701L;

    @Autowired
    private OrderReserveService orderReserveService;

    @Autowired
    private IyzicoPaymentService iyzicoPaymentService;

    @Autowired
    private IyzicoSignatureService iyzicoSignatureService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        createOrderTablesIfNeeded();

        safeDelete("payment_attempts");
        safeDelete("order_events");
        safeDelete("orders");
        safeDelete("order_reserve_requests");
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
            "Adana Firin Ltd.",
            "Adana Firin",
            "BAKERY",
            "+100551110000",
            "Ataturk Cad. 14",
            "Seyhan",
            "Adana",
            "ACTIVE",
            "Pickup penceresi kapanisindan 30 dk sonrasina kadar tolerans vardir.",
            OffsetDateTime.now()
        );

        jdbcTemplate.update("""
            INSERT INTO surprise_bag_batches (
                id, store_id, title, description, estimated_retail_value, sale_price,
                currency, stock_total, reserved_qty, redeemed_qty, cancelled_qty,
                pickup_start_at, pickup_end_at, sale_end_at, status,
                food_safety_disclaimer, allergen_note, created_by, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            TEST_BATCH_ID,
            TEST_STORE_ID,
            "Aksam Paketi",
            "Gun sonu surpriz paket",
            210.00,
            89.90,
            "TRY",
            1,
            0,
            0,
            0,
            OffsetDateTime.now().plusHours(2),
            OffsetDateTime.now().plusHours(4),
            OffsetDateTime.now().plusHours(1),
            "PUBLISHED",
            "Alerjen bilgilerini magaza gorevlisinden isteyin.",
            "Gluten icerebilir",
            9001L,
            OffsetDateTime.now()
        );
    }

    @Test
    void shouldMarkOrderPaidReservedAndIgnoreDuplicateCallback() {
        ReserveOrderResponse reserved = reserveOrder("reserve-int-pay-1");

        PaymentInitResponse initResponse = iyzicoPaymentService.initPayment(
            new InitPaymentCommand(reserved.orderId(), TEST_CUSTOMER_ID, "pay-int-1")
        );

        String signature = iyzicoSignatureService.sign(
            reserved.orderId(),
            "pay-int-1",
            "iyzi-ref-success-1",
            IyzicoCallbackStatus.SUCCESS
        );

        ProcessPaymentCallbackCommand callback = new ProcessPaymentCallbackCommand(
            reserved.orderId(),
            "pay-int-1",
            "iyzi-ref-success-1",
            IyzicoCallbackStatus.SUCCESS,
            "{\"paymentStatus\":\"SUCCESS\"}",
            signature
        );

        IyzicoCallbackResponse first = iyzicoPaymentService.processCallback(callback);
        IyzicoCallbackResponse duplicate = iyzicoPaymentService.processCallback(callback);

        String orderStatus = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            reserved.orderId()
        );
        Integer confirmEventCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM order_events WHERE order_id = ? AND reason = 'PAYMENT_CONFIRMED'",
            Integer.class,
            reserved.orderId()
        );

        assertThat(initResponse.paymentStatus().name()).isEqualTo("INITIATED");
        assertThat(first.processed()).isTrue();
        assertThat(duplicate.processed()).isFalse();
        assertThat(first.orderStatus()).isEqualTo(OrderStatus.PAID_RESERVED);
        assertThat(orderStatus).isEqualTo("PAID_RESERVED");
        assertThat(confirmEventCount).isEqualTo(1);
    }

    @Test
    void shouldCancelOrderAndReleaseStockWhenPaymentFails() {
        ReserveOrderResponse reserved = reserveOrder("reserve-int-pay-2");

        iyzicoPaymentService.initPayment(new InitPaymentCommand(reserved.orderId(), TEST_CUSTOMER_ID, "pay-int-2"));

        String signature = iyzicoSignatureService.sign(
            reserved.orderId(),
            "pay-int-2",
            "iyzi-ref-failed-1",
            IyzicoCallbackStatus.FAILED
        );

        IyzicoCallbackResponse failed = iyzicoPaymentService.processCallback(new ProcessPaymentCallbackCommand(
            reserved.orderId(),
            "pay-int-2",
            "iyzi-ref-failed-1",
            IyzicoCallbackStatus.FAILED,
            "{\"paymentStatus\":\"FAILED\"}",
            signature
        ));

        String orderStatus = jdbcTemplate.queryForObject(
            "SELECT status FROM orders WHERE id = ?",
            String.class,
            reserved.orderId()
        );
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?",
            Integer.class,
            TEST_BATCH_ID
        );
        Integer failedEventCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM order_events WHERE order_id = ? AND reason = 'PAYMENT_FAILED'",
            Integer.class,
            reserved.orderId()
        );

        assertThat(failed.processed()).isTrue();
        assertThat(failed.orderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(orderStatus).isEqualTo("CANCELLED");
        assertThat(reservedQty).isEqualTo(0);
        assertThat(failedEventCount).isEqualTo(1);
    }

    @Test
    void shouldRejectInvalidCallbackSignature() {
        ReserveOrderResponse reserved = reserveOrder("reserve-int-pay-3");
        iyzicoPaymentService.initPayment(new InitPaymentCommand(reserved.orderId(), TEST_CUSTOMER_ID, "pay-int-3"));

        ProcessPaymentCallbackCommand invalidCallback = new ProcessPaymentCallbackCommand(
            reserved.orderId(),
            "pay-int-3",
            "iyzi-ref-invalid-1",
            IyzicoCallbackStatus.SUCCESS,
            "{\"paymentStatus\":\"SUCCESS\"}",
            "invalid-signature"
        );

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(invalidCallback))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("Invalid iyzico callback signature");
    }

    private ReserveOrderResponse reserveOrder(String idempotencyKey) {
        return orderReserveService.reserve(new ReserveOrderCommand(TEST_BATCH_ID, TEST_CUSTOMER_ID, idempotencyKey));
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

        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS order_reserve_requests (
                id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                idempotency_key VARCHAR(120) NOT NULL UNIQUE,
                customer_user_id BIGINT NOT NULL,
                batch_id BIGINT NOT NULL,
                order_id BIGINT,
                status VARCHAR(32) NOT NULL,
                created_at TIMESTAMP WITH TIME ZONE NOT NULL,
                updated_at TIMESTAMP WITH TIME ZONE NOT NULL
            )
            """);

        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS payment_attempts (
                id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                order_id BIGINT NOT NULL,
                provider VARCHAR(40) NOT NULL,
                provider_reference VARCHAR(120),
                idempotency_key VARCHAR(120) NOT NULL UNIQUE,
                status VARCHAR(32) NOT NULL,
                amount NUMERIC(10,2) NOT NULL,
                currency VARCHAR(3) NOT NULL,
                raw_callback_payload CLOB,
                created_at TIMESTAMP WITH TIME ZONE NOT NULL,
                finalized_at TIMESTAMP WITH TIME ZONE
            )
            """);
    }

    private void safeDelete(String tableName) {
        try {
            jdbcTemplate.execute("DELETE FROM " + tableName);
        } catch (DataAccessException ignored) {
            // Some tests create a subset of tables, so cleanup must be tolerant.
        }
    }
}
