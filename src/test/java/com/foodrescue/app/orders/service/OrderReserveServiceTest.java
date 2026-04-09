package com.foodrescue.app.orders.service;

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
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.repository.BatchPricingSnapshot;
import com.foodrescue.app.orders.repository.NoShowPenaltySnapshot;
import com.foodrescue.app.orders.repository.OrderReserveRepository;
import com.foodrescue.app.orders.repository.ReservedOrderSnapshot;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderReserveServiceTest {

    @Mock
    private OrderReserveRepository orderReserveRepository;

    private OrderReserveService orderReserveService;

    @BeforeEach
    void setUp() {
        orderReserveService = new OrderReserveService(orderReserveRepository, 10);
    }

    @Test
    void shouldReturnExistingOrderForIdempotentRequest() {
        ReservedOrderSnapshot existing = new ReservedOrderSnapshot(
            44L,
            9L,
            101L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(79.90),
            "TRY",
            OffsetDateTime.parse("2026-04-06T10:00:00Z")
        );
        when(orderReserveRepository.findSuccessfulReserveByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        ReserveOrderResponse response = orderReserveService.reserve(new ReserveOrderCommand(9L, 101L, "idem-1"));

        assertThat(response.orderId()).isEqualTo(44L);
        verify(orderReserveRepository, never()).tryReserveStock(anyLong(), any());
    }

    @Test
    void shouldReserveOrderWhenStockAvailable() {
        when(orderReserveRepository.findSuccessfulReserveByIdempotencyKey("idem-2")).thenReturn(Optional.empty());
        when(orderReserveRepository.findNoShowPenaltySnapshot(eq(202L), any())).thenReturn(new NoShowPenaltySnapshot(0, null));
        when(orderReserveRepository.createReserveRequest("idem-2", 202L, 12L)).thenReturn(true);
        when(orderReserveRepository.tryReserveStock(anyLong(), any())).thenReturn(true);
        when(orderReserveRepository.findBatchPricing(12L)).thenReturn(Optional.of(new BatchPricingSnapshot(
            12L,
            BigDecimal.valueOf(99.90),
            "TRY"
        )));
        when(orderReserveRepository.insertOrder(anyLong(), anyLong(), any(), any(), anyString(), any(), anyString())).thenReturn(555L);

        ReserveOrderResponse response = orderReserveService.reserve(new ReserveOrderCommand(12L, 202L, "idem-2"));

        assertThat(response.orderId()).isEqualTo(555L);
        assertThat(response.status()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        verify(orderReserveRepository).linkReserveRequestToOrder("idem-2", 555L);
    }

    @Test
    void shouldThrowNotFoundWhenBatchMissing() {
        when(orderReserveRepository.findSuccessfulReserveByIdempotencyKey("idem-3")).thenReturn(Optional.empty());
        when(orderReserveRepository.findNoShowPenaltySnapshot(eq(202L), any())).thenReturn(new NoShowPenaltySnapshot(0, null));
        when(orderReserveRepository.createReserveRequest("idem-3", 202L, 999L)).thenReturn(true);
        when(orderReserveRepository.tryReserveStock(anyLong(), any())).thenReturn(false);
        when(orderReserveRepository.batchExists(999L)).thenReturn(false);

        assertThatThrownBy(() -> orderReserveService.reserve(new ReserveOrderCommand(999L, 202L, "idem-3")))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Batch not found");
    }

    @Test
    void shouldThrowConflictWhenBatchUnavailable() {
        when(orderReserveRepository.findSuccessfulReserveByIdempotencyKey("idem-4")).thenReturn(Optional.empty());
        when(orderReserveRepository.findNoShowPenaltySnapshot(eq(202L), any())).thenReturn(new NoShowPenaltySnapshot(0, null));
        when(orderReserveRepository.createReserveRequest("idem-4", 202L, 10L)).thenReturn(true);
        when(orderReserveRepository.tryReserveStock(anyLong(), any())).thenReturn(false);
        when(orderReserveRepository.batchExists(10L)).thenReturn(true);

        assertThatThrownBy(() -> orderReserveService.reserve(new ReserveOrderCommand(10L, 202L, "idem-4")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("not available");
    }

    @Test
    void shouldBlockReserveWhenNoShowPenaltyIsActive() {
        when(orderReserveRepository.findSuccessfulReserveByIdempotencyKey("idem-5")).thenReturn(Optional.empty());
        when(orderReserveRepository.findNoShowPenaltySnapshot(eq(303L), any()))
            .thenReturn(new NoShowPenaltySnapshot(3, OffsetDateTime.now().minusHours(2)));

        assertThatThrownBy(() -> orderReserveService.reserve(new ReserveOrderCommand(12L, 303L, "idem-5")))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("temporarily blocked");

        verify(orderReserveRepository, never()).createReserveRequest(anyString(), anyLong(), anyLong());
    }
}
