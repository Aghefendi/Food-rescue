package com.foodrescue.app.orders.service;

import com.github.benmanes.caffeine.cache.Caffeine;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ActiveOrderResponse;
import com.foodrescue.app.orders.dto.AdminRefundOrderResponse;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.dto.MerchantDailySalesSummaryResponse;
import com.foodrescue.app.orders.dto.RedeemOrderResponse;
import com.foodrescue.app.orders.repository.ActiveOrderView;
import com.foodrescue.app.orders.repository.CustomerCancelCandidate;
import com.foodrescue.app.orders.repository.MerchantDailySalesSummaryView;
import com.foodrescue.app.orders.repository.OrderLifecycleRepository;
import com.foodrescue.app.orders.repository.RedeemCandidate;
import com.foodrescue.app.orders.repository.RefundCandidate;
import com.foodrescue.app.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderLifecycleServiceTest {

    @Mock
    private OrderLifecycleRepository orderLifecycleRepository;

    @Mock
    private OrderQrTokenService orderQrTokenService;

    private OrderLifecycleService orderLifecycleService;

    @BeforeEach
    void setUp() {
        orderLifecycleService = new OrderLifecycleService(
            orderLifecycleRepository,
            orderQrTokenService,
            30,
            3,
            10,
            Caffeine.newBuilder().build()
        );
    }

    @Test
    void shouldReturnActiveOrdersWithQrTokens() {
        OffsetDateTime pickupStart = OffsetDateTime.now().minusMinutes(15);
        OffsetDateTime pickupEnd = OffsetDateTime.now().plusMinutes(45);

        when(orderLifecycleRepository.findActiveOrdersByCustomer(5001L)).thenReturn(List.of(new ActiveOrderView(
            81L,
            901L,
            3001L,
            OrderStatus.PAID_RESERVED,
            BigDecimal.valueOf(89.90),
            "TRY",
            pickupStart,
            pickupEnd,
            "123456"
        )));
        when(orderQrTokenService.generateToken(81L, "123456")).thenReturn("qr-token-1");

        List<ActiveOrderResponse> response = orderLifecycleService.getActiveOrders(5001L);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).pickupQrToken()).isEqualTo("qr-token-1");
        assertThat(response.get(0).pickupCode()).isEqualTo("123456");
    }

    @Test
    void shouldRedeemOrderWithPickupCode() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.PAID_RESERVED)));
        when(orderLifecycleRepository.redeemOrder(eq(81L), eq("123456"), any(OffsetDateTime.class))).thenReturn(true);

        RedeemOrderResponse response = orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, "123456", null));

        assertThat(response.status()).isEqualTo(OrderStatus.REDEEMED);
        verify(orderLifecycleRepository).markBatchAsRedeemed(901L);
        verify(orderLifecycleRepository).insertOrderEvent(81L, OrderStatus.PAID_RESERVED, OrderStatus.REDEEMED, "ORDER_REDEEMED");
    }

    @Test
    void shouldRedeemOrderWithQrToken() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.PAID_RESERVED)));
        when(orderQrTokenService.parseAndVerify("qr-token")).thenReturn(new OrderQrTokenPayload(81L, "123456"));
        when(orderLifecycleRepository.redeemOrder(eq(81L), eq("123456"), any(OffsetDateTime.class))).thenReturn(true);

        RedeemOrderResponse response = orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, null, "qr-token"));

        assertThat(response.status()).isEqualTo(OrderStatus.REDEEMED);
    }

    @Test
    void shouldRejectRedeemForWrongStore() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.PAID_RESERVED)));

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(9999L, "123456", null)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("does not belong to store");
    }

    @Test
    void shouldRejectRedeemWhenOrderNotInPaidReserved() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.REDEEMED)));

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, "123456", null)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("not redeemable");
    }

    @Test
    void shouldRejectRedeemWhenQrTokenOrderMismatches() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.PAID_RESERVED)));
        when(orderQrTokenService.parseAndVerify("qr-token")).thenReturn(new OrderQrTokenPayload(99L, "123456"));

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, null, "qr-token")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("does not match order");

        verify(orderLifecycleRepository, never()).redeemOrder(eq(81L), eq("123456"), any(OffsetDateTime.class));
    }

    @Test
    void shouldLockRedeemAfterRepeatedInvalidAttempts() {
        when(orderLifecycleRepository.findRedeemCandidate(81L)).thenReturn(Optional.of(candidate(OrderStatus.PAID_RESERVED)));

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, "000000", null)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup credential");

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, "000001", null)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup credential");

        assertThatThrownBy(() -> orderLifecycleService.redeem(81L, new RedeemOrderCommand(3001L, "000002", null)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Too many invalid pickup attempts");

        verify(orderLifecycleRepository, never()).redeemOrder(eq(81L), any(), any(OffsetDateTime.class));
    }

    @Test
    void shouldCancelPaidReservedOrderBeforePickupStart() {
        when(orderLifecycleRepository.findCustomerCancelCandidate(81L, 5001L)).thenReturn(Optional.of(
            new CustomerCancelCandidate(
                81L,
                901L,
                OrderStatus.PAID_RESERVED,
                OffsetDateTime.now().plusMinutes(30),
                null
            )
        ));
        when(orderLifecycleRepository.cancelOrderByCustomer(eq(81L), any(OffsetDateTime.class))).thenReturn(true);

        CancelOrderResponse response = orderLifecycleService.cancelOrder(81L, 5001L);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderLifecycleRepository).markBatchAsRefundedFromReserve(901L);
        verify(orderLifecycleRepository).insertOrderEvent(81L, OrderStatus.PAID_RESERVED, OrderStatus.CANCELLED, "CUSTOMER_CANCELLED");
    }

    @Test
    void shouldRejectCancelAfterPickupStart() {
        when(orderLifecycleRepository.findCustomerCancelCandidate(81L, 5001L)).thenReturn(Optional.of(
            new CustomerCancelCandidate(
                81L,
                901L,
                OrderStatus.PAID_RESERVED,
                OffsetDateTime.now().minusMinutes(1),
                null
            )
        ));

        assertThatThrownBy(() -> orderLifecycleService.cancelOrder(81L, 5001L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("after pickup window starts");

        verify(orderLifecycleRepository, never()).cancelOrderByCustomer(eq(81L), any(OffsetDateTime.class));
    }

    @Test
    void shouldReturnNoOpWhenOrderAlreadyCancelled() {
        OffsetDateTime cancelledAt = OffsetDateTime.now().minusMinutes(5);
        when(orderLifecycleRepository.findCustomerCancelCandidate(81L, 5001L)).thenReturn(Optional.of(
            new CustomerCancelCandidate(
                81L,
                901L,
                OrderStatus.CANCELLED,
                OffsetDateTime.now().plusMinutes(30),
                cancelledAt
            )
        ));

        CancelOrderResponse response = orderLifecycleService.cancelOrder(81L, 5001L);

        assertThat(response.previousStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(response.cancelledAt()).isEqualTo(cancelledAt);
        verify(orderLifecycleRepository, never()).cancelOrderByCustomer(eq(81L), any(OffsetDateTime.class));
        verify(orderLifecycleRepository, never()).markBatchAsRefundedFromReserve(any());
        verify(orderLifecycleRepository, never()).insertOrderEvent(eq(81L), any(), any(), any());
    }

    @Test
    void shouldReturnDailySalesSummary() {
        LocalDate fromDate = LocalDate.parse("2026-04-01");
        LocalDate toDate = LocalDate.parse("2026-04-07");
        when(orderLifecycleRepository.findDailySalesSummary(3001L, fromDate, toDate)).thenReturn(List.of(
            new MerchantDailySalesSummaryView(
                LocalDate.parse("2026-04-07"),
                10,
                7,
                2,
                1,
                BigDecimal.valueOf(699.30),
                BigDecimal.valueOf(89.90)
            )
        ));

        List<MerchantDailySalesSummaryResponse> response = orderLifecycleService.getDailySalesSummary(3001L, fromDate, toDate);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).netRevenue()).isEqualByComparingTo("609.40");
    }

    @Test
    void shouldRejectDailySummaryWhenDateRangeInvalid() {
        assertThatThrownBy(() -> orderLifecycleService.getDailySalesSummary(
            3001L,
            LocalDate.parse("2026-04-08"),
            LocalDate.parse("2026-04-07")
        ))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("fromDate cannot be after toDate");
    }

    @Test
    void shouldRefundPaidReservedOrderAndReleaseReserveStock() {
        when(orderLifecycleRepository.findRefundCandidate(81L))
            .thenReturn(Optional.of(new RefundCandidate(81L, 901L, OrderStatus.PAID_RESERVED, "NONE")));
        when(orderLifecycleRepository.markOrderRefunded(eq(81L), any(OffsetDateTime.class))).thenReturn(true);

        AdminRefundOrderResponse response = orderLifecycleService.refund(81L, "CUSTOMER_COMPLAINT");

        assertThat(response.status()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(response.refundStatus()).isEqualTo("REFUNDED");
        verify(orderLifecycleRepository).markBatchAsRefundedFromReserve(901L);
        verify(orderLifecycleRepository).insertOrderEvent(81L, OrderStatus.PAID_RESERVED, OrderStatus.REFUNDED, "CUSTOMER_COMPLAINT");
    }

    @Test
    void shouldRejectWhenOrderAlreadyRefunded() {
        when(orderLifecycleRepository.findRefundCandidate(81L))
            .thenReturn(Optional.of(new RefundCandidate(81L, 901L, OrderStatus.REFUNDED, "REFUNDED")));

        assertThatThrownBy(() -> orderLifecycleService.refund(81L, "CUSTOMER_COMPLAINT"))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("already refunded");

        verify(orderLifecycleRepository, never()).markOrderRefunded(eq(81L), any(OffsetDateTime.class));
    }

    private RedeemCandidate candidate(OrderStatus status) {
        return new RedeemCandidate(
            81L,
            901L,
            3001L,
            status,
            "123456",
            OffsetDateTime.now().minusHours(1),
            OffsetDateTime.now().plusHours(1)
        );
    }
}
