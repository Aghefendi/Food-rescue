package com.foodrescue.app.payments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import com.foodrescue.app.payments.dto.IyzicoCallbackResponse;
import com.foodrescue.app.payments.dto.PaymentInitResponse;
import com.foodrescue.app.payments.repository.OrderPaymentSnapshot;
import com.foodrescue.app.payments.repository.PaymentAttemptSnapshot;
import com.foodrescue.app.payments.repository.PaymentRepository;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

@ExtendWith(MockitoExtension.class)
class IyzicoPaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private IyzicoSignatureService signatureService;

    private MeterRegistry meterRegistry;
    private IyzicoPaymentService iyzicoPaymentService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        iyzicoPaymentService = new IyzicoPaymentService(
            paymentRepository,
            signatureService,
            "https://sandbox.iyzico.local/checkout",
            meterRegistry
        );
    }

    @Test
    void shouldCreatePaymentAttemptWhenOrderIsPending() {
        OrderPaymentSnapshot order = pendingOrder();
        PaymentAttemptSnapshot createdAttempt = new PaymentAttemptSnapshot(
            500L,
            901L,
            "IYZICO",
            null,
            "pay-idem-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now(),
            null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("pay-idem-1"))
            .thenReturn(Optional.empty(), Optional.of(createdAttempt));
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));
        when(paymentRepository.insertPaymentAttempt(
            anyLong(),
            anyString(),
            anyString(),
            any(PaymentAttemptStatus.class),
            any(BigDecimal.class),
            anyString(),
            any(OffsetDateTime.class)
        ))
            .thenReturn(500L);

        PaymentInitResponse response = iyzicoPaymentService.initPayment(new InitPaymentCommand(901L, 7001L, "pay-idem-1"));

        assertThat(response.paymentAttemptId()).isEqualTo(500L);
        assertThat(response.paymentStatus()).isEqualTo(PaymentAttemptStatus.INITIATED);
        assertThat(response.checkoutUrl()).contains("conversationId=pay-idem-1");
    }

    @Test
    void shouldReturnExistingAttemptForIdempotencyKey() {
        PaymentAttemptSnapshot existing = new PaymentAttemptSnapshot(
            610L,
            901L,
            "IYZICO",
            null,
            "pay-idem-2",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now().minusMinutes(1),
            null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("pay-idem-2")).thenReturn(Optional.of(existing));
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(pendingOrder()));

        PaymentInitResponse response = iyzicoPaymentService.initPayment(new InitPaymentCommand(901L, 7001L, "pay-idem-2"));

        assertThat(response.paymentAttemptId()).isEqualTo(610L);
        verify(paymentRepository, never()).insertPaymentAttempt(anyLong(), anyString(), anyString(), any(), any(), anyString(), any());
    }

    @Test
    void shouldRejectCallbackWhenSignatureIsInvalid() {
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L,
            "pay-idem-3",
            "prov-ref-1",
            IyzicoCallbackStatus.SUCCESS,
            "{}",
            "invalid"
        );

        when(signatureService.verify(command)).thenReturn(false);

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(command))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("Invalid iyzico callback signature");

        assertThat(meterRegistry.get("foodrescue.payments.callback.events")
            .tag("status", "success")
            .tag("processed", "false")
            .tag("outcome", "invalid_signature")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    @Test
    void shouldMarkOrderPaidWhenCallbackSucceeds() {
        PaymentAttemptSnapshot initiated = new PaymentAttemptSnapshot(
            710L,
            901L,
            "IYZICO",
            null,
            "pay-idem-4",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now().minusMinutes(2),
            null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L,
            "pay-idem-4",
            "prov-ref-2",
            IyzicoCallbackStatus.SUCCESS,
            "{\"status\":\"SUCCESS\"}",
            "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("pay-idem-4")).thenReturn(Optional.of(initiated));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(710L),
            eq(PaymentAttemptStatus.SUCCESS),
            eq("prov-ref-2"),
            anyString(),
            any(OffsetDateTime.class)
        ))
            .thenReturn(true);
        when(paymentRepository.markOrderAsPaidReserved(901L)).thenReturn(true);
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.PAID_RESERVED));

        IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(command);

        assertThat(response.processed()).isTrue();
        assertThat(response.orderStatus()).isEqualTo(OrderStatus.PAID_RESERVED);
        assertThat(response.paymentStatus()).isEqualTo(PaymentAttemptStatus.SUCCESS);
        verify(paymentRepository).insertOrderEvent(901L, OrderStatus.PAYMENT_PENDING, OrderStatus.PAID_RESERVED, "PAYMENT_CONFIRMED");
        assertThat(meterRegistry.get("foodrescue.payments.callback.events")
            .tag("status", "success")
            .tag("processed", "true")
            .tag("outcome", "applied")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    @Test
    void shouldReturnNoOpForAlreadyFinalizedCallback() {
        PaymentAttemptSnapshot finalizedAttempt = new PaymentAttemptSnapshot(
            810L,
            901L,
            "IYZICO",
            "prov-ref-3",
            "pay-idem-5",
            PaymentAttemptStatus.SUCCESS,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now().minusMinutes(4),
            OffsetDateTime.now().minusMinutes(3)
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L,
            "pay-idem-5",
            "prov-ref-3",
            IyzicoCallbackStatus.SUCCESS,
            "{}",
            "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("pay-idem-5")).thenReturn(Optional.of(finalizedAttempt));
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.PAID_RESERVED));

        IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(command);

        assertThat(response.processed()).isFalse();
        assertThat(response.paymentStatus()).isEqualTo(PaymentAttemptStatus.SUCCESS);
        verify(paymentRepository, never()).finalizeAttempt(anyLong(), any(), anyString(), anyString(), any());
    }

    @Test
    void shouldCancelOrderAndReleaseStockWhenPaymentFails() {
        PaymentAttemptSnapshot initiated = new PaymentAttemptSnapshot(
            910L,
            901L,
            "IYZICO",
            null,
            "pay-idem-6",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now().minusMinutes(3),
            null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L,
            "pay-idem-6",
            "prov-ref-4",
            IyzicoCallbackStatus.FAILED,
            "{\"status\":\"FAILED\"}",
            "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("pay-idem-6")).thenReturn(Optional.of(initiated));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(910L),
            eq(PaymentAttemptStatus.FAILED),
            eq("prov-ref-4"),
            anyString(),
            any(OffsetDateTime.class)
        ))
            .thenReturn(true);
        when(paymentRepository.cancelOrderForFailedPayment(eq(901L), any(OffsetDateTime.class))).thenReturn(true);
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.CANCELLED));

        IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(command);

        assertThat(response.processed()).isTrue();
        assertThat(response.orderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(response.paymentStatus()).isEqualTo(PaymentAttemptStatus.FAILED);
        verify(paymentRepository).releaseReservedStock(1201L);
        verify(paymentRepository).insertOrderEvent(901L, OrderStatus.PAYMENT_PENDING, OrderStatus.CANCELLED, "PAYMENT_FAILED");
    }

    // ─── initPayment: new test cases ────────────────────────────────────────────

    @Test
    void shouldRejectInitWhenOrderNotFound() {
        when(paymentRepository.findAttemptByIdempotencyKey("idem-nf-1")).thenReturn(Optional.empty());
        when(paymentRepository.findOrderSnapshot(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(999L, 7001L, "idem-nf-1")))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Order not found");
    }

    @Test
    void shouldRejectInitWhenOrderBelongsToDifferentCustomer() {
        OrderPaymentSnapshot order = pendingOrder(); // customerUserId = 7001
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cust-1")).thenReturn(Optional.empty());
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 9999L, "idem-cust-1")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Order does not belong to customer");
    }

    @Test
    void shouldRejectInitWhenOrderNotInPaymentPendingState() {
        OrderPaymentSnapshot paidOrder = new OrderPaymentSnapshot(
            901L, 1201L, 7001L,
            OrderStatus.PAID_RESERVED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().plusMinutes(8)
        );
        when(paymentRepository.findAttemptByIdempotencyKey("idem-state-1")).thenReturn(Optional.empty());
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(paidOrder));

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-state-1")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Order is not in PAYMENT_PENDING state");
    }

    @Test
    void shouldRejectInitWhenReserveExpired() {
        OrderPaymentSnapshot expiredOrder = new OrderPaymentSnapshot(
            901L, 1201L, 7001L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(5) // expired 5 minutes ago
        );
        when(paymentRepository.findAttemptByIdempotencyKey("idem-exp-1")).thenReturn(Optional.empty());
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(expiredOrder));

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-exp-1")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Reserve already expired");
    }

    @Test
    void shouldRejectInitWhenIdempotencyKeyUsedForDifferentOrder() {
        PaymentAttemptSnapshot existingForOtherOrder = new PaymentAttemptSnapshot(
            600L, 888L, "IYZICO", null, "idem-diff-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(50.00), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );
        when(paymentRepository.findAttemptByIdempotencyKey("idem-diff-1"))
            .thenReturn(Optional.of(existingForOtherOrder));

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-diff-1")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Idempotency key already used for another order");
    }

    @Test
    void shouldHandleDuplicateKeyExceptionDuringInit() {
        OrderPaymentSnapshot order = pendingOrder();
        PaymentAttemptSnapshot raceWinner = new PaymentAttemptSnapshot(
            550L, 901L, "IYZICO", null, "idem-dup-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now(), null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("idem-dup-1"))
            .thenReturn(Optional.empty())           // first call: not found
            .thenReturn(Optional.of(raceWinner));    // after DuplicateKeyException
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));
        when(paymentRepository.insertPaymentAttempt(
            anyLong(), anyString(), anyString(), any(), any(), anyString(), any()
        )).thenThrow(new DuplicateKeyException("Duplicate idempotency key"));

        PaymentInitResponse response = iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-dup-1"));

        assertThat(response.paymentAttemptId()).isEqualTo(550L);
        assertThat(response.paymentStatus()).isEqualTo(PaymentAttemptStatus.INITIATED);
    }

    @Test
    void shouldHandleDuplicateKeyExceptionForDifferentOrder() {
        OrderPaymentSnapshot order = pendingOrder();
        PaymentAttemptSnapshot raceWinnerDifferentOrder = new PaymentAttemptSnapshot(
            551L, 888L, "IYZICO", null, "idem-dup-2",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now(), null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("idem-dup-2"))
            .thenReturn(Optional.empty())                       // first call
            .thenReturn(Optional.of(raceWinnerDifferentOrder)); // after DuplicateKeyException
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));
        when(paymentRepository.insertPaymentAttempt(
            anyLong(), anyString(), anyString(), any(), any(), anyString(), any()
        )).thenThrow(new DuplicateKeyException("Duplicate idempotency key"));

        assertThatThrownBy(() -> iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-dup-2")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Idempotency key already used for another order");
    }

    @Test
    void shouldVerifyCheckoutUrlContainsOrderId() {
        OrderPaymentSnapshot order = pendingOrder();
        PaymentAttemptSnapshot createdAttempt = new PaymentAttemptSnapshot(
            501L, 901L, "IYZICO", null, "idem-url-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now(), null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("idem-url-1"))
            .thenReturn(Optional.empty(), Optional.of(createdAttempt));
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));
        when(paymentRepository.insertPaymentAttempt(
            anyLong(), anyString(), anyString(), any(), any(), anyString(), any()
        )).thenReturn(501L);

        PaymentInitResponse response = iyzicoPaymentService.initPayment(
            new InitPaymentCommand(901L, 7001L, "idem-url-1"));

        assertThat(response.checkoutUrl()).contains("orderId=901");
    }

    @Test
    void shouldRecordInitMetricOnCreation() {
        OrderPaymentSnapshot order = pendingOrder();
        PaymentAttemptSnapshot createdAttempt = new PaymentAttemptSnapshot(
            502L, 901L, "IYZICO", null, "idem-metric-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now(), null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("idem-metric-1"))
            .thenReturn(Optional.empty(), Optional.of(createdAttempt));
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(order));
        when(paymentRepository.insertPaymentAttempt(
            anyLong(), anyString(), anyString(), any(), any(), anyString(), any()
        )).thenReturn(502L);

        iyzicoPaymentService.initPayment(new InitPaymentCommand(901L, 7001L, "idem-metric-1"));

        assertThat(meterRegistry.get("foodrescue.payments.init.requests")
            .tag("outcome", "created")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    @Test
    void shouldRecordInitMetricOnReplay() {
        PaymentAttemptSnapshot existing = new PaymentAttemptSnapshot(
            611L, 901L, "IYZICO", null, "idem-metric-2",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(1), null
        );

        when(paymentRepository.findAttemptByIdempotencyKey("idem-metric-2"))
            .thenReturn(Optional.of(existing));
        when(paymentRepository.findOrderSnapshot(901L)).thenReturn(Optional.of(pendingOrder()));

        iyzicoPaymentService.initPayment(new InitPaymentCommand(901L, 7001L, "idem-metric-2"));

        assertThat(meterRegistry.get("foodrescue.payments.init.requests")
            .tag("outcome", "replay")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    // ─── processCallback: new test cases ────────────────────────────────────────

    @Test
    void shouldRejectCallbackWhenAttemptNotFound() {
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-nf-1", "prov-ref-10",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-nf-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(command))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Payment attempt not found");
    }

    @Test
    void shouldRejectCallbackWhenOrderIdMismatch() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            720L, 888L, "IYZICO", null, "idem-cb-mm-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-mm-1", "prov-ref-11",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-mm-1")).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(command))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Order mismatch");
    }

    @Test
    void shouldHandleFinalizeReturnsFalse() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            730L, 901L, "IYZICO", null, "idem-cb-fin-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-fin-1", "prov-ref-12",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-fin-1"))
            .thenReturn(Optional.of(attempt));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(730L), eq(PaymentAttemptStatus.SUCCESS), eq("prov-ref-12"), anyString(), any(OffsetDateTime.class)
        )).thenReturn(false);

        IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(command);

        assertThat(response.processed()).isFalse();
    }

    @Test
    void shouldHandleDuplicateProviderReference() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            740L, 901L, "IYZICO", null, "idem-cb-dpref-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-dpref-1", "prov-ref-dup",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-dpref-1")).thenReturn(Optional.of(attempt));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(740L), eq(PaymentAttemptStatus.SUCCESS), eq("prov-ref-dup"), anyString(), any(OffsetDateTime.class)
        )).thenThrow(new DuplicateKeyException("Duplicate provider reference"));

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(command))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Provider reference already processed");
    }

    @Test
    void shouldNotReleaseStockWhenCancelFails() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            750L, 901L, "IYZICO", null, "idem-cb-norel-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-norel-1", "prov-ref-13",
            IyzicoCallbackStatus.FAILED, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-norel-1")).thenReturn(Optional.of(attempt));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(750L), eq(PaymentAttemptStatus.FAILED), eq("prov-ref-13"), anyString(), any(OffsetDateTime.class)
        )).thenReturn(true);
        when(paymentRepository.cancelOrderForFailedPayment(eq(901L), any(OffsetDateTime.class))).thenReturn(false);
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.PAYMENT_PENDING));

        iyzicoPaymentService.processCallback(command);

        verify(paymentRepository, never()).releaseReservedStock(anyLong());
    }

    @Test
    void shouldHandleNullRawPayload() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            760L, 901L, "IYZICO", null, "idem-cb-null-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-null-1", "prov-ref-14",
            IyzicoCallbackStatus.SUCCESS, null, "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-null-1")).thenReturn(Optional.of(attempt));
        when(paymentRepository.findOrderSnapshotForUpdate(901L)).thenReturn(Optional.of(pendingOrder()));
        when(paymentRepository.finalizeAttempt(
            eq(760L), eq(PaymentAttemptStatus.SUCCESS), eq("prov-ref-14"), eq(""), any(OffsetDateTime.class)
        )).thenReturn(true);
        when(paymentRepository.markOrderAsPaidReserved(901L)).thenReturn(true);
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.PAID_RESERVED));

        IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(command);

        assertThat(response.processed()).isTrue();
        verify(paymentRepository).finalizeAttempt(
            eq(760L), eq(PaymentAttemptStatus.SUCCESS), eq("prov-ref-14"), eq(""), any(OffsetDateTime.class)
        );
    }

    @Test
    void shouldRecordCallbackMetricOnOrderMismatch() {
        PaymentAttemptSnapshot attempt = new PaymentAttemptSnapshot(
            770L, 888L, "IYZICO", null, "idem-cb-met-1",
            PaymentAttemptStatus.INITIATED,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(2), null
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-met-1", "prov-ref-15",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-met-1")).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> iyzicoPaymentService.processCallback(command))
            .isInstanceOf(ConflictException.class);

        assertThat(meterRegistry.get("foodrescue.payments.callback.events")
            .tag("status", "success")
            .tag("processed", "false")
            .tag("outcome", "order_mismatch")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    @Test
    void shouldRecordCallbackMetricOnAlreadyFinalized() {
        PaymentAttemptSnapshot finalizedAttempt = new PaymentAttemptSnapshot(
            780L, 901L, "IYZICO", "prov-ref-16", "idem-cb-met-2",
            PaymentAttemptStatus.SUCCESS,
            BigDecimal.valueOf(89.90), "TRY",
            OffsetDateTime.now().minusMinutes(4),
            OffsetDateTime.now().minusMinutes(3)
        );

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            901L, "idem-cb-met-2", "prov-ref-16",
            IyzicoCallbackStatus.SUCCESS, "{}", "signature"
        );

        when(signatureService.verify(command)).thenReturn(true);
        when(paymentRepository.findAttemptByIdempotencyKey("idem-cb-met-2")).thenReturn(Optional.of(finalizedAttempt));
        when(paymentRepository.findOrderStatus(901L)).thenReturn(Optional.of(OrderStatus.PAID_RESERVED));

        iyzicoPaymentService.processCallback(command);

        assertThat(meterRegistry.get("foodrescue.payments.callback.events")
            .tag("status", "success")
            .tag("processed", "false")
            .tag("outcome", "already_finalized")
            .counter()
            .count()).isEqualTo(1.0d);
    }

    private OrderPaymentSnapshot pendingOrder() {
        return new OrderPaymentSnapshot(
            901L,
            1201L,
            7001L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.now().plusMinutes(8)
        );
    }
}
