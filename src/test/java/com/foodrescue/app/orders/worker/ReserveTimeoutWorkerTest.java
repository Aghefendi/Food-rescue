package com.foodrescue.app.orders.worker;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.orders.repository.ExpiredPendingOrder;
import com.foodrescue.app.orders.repository.OrderReserveRepository;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class ReserveTimeoutWorkerTest {

    @Mock
    private OrderReserveRepository orderReserveRepository;

    @Mock
    private TransactionTemplate txTemplate;

    private SimpleMeterRegistry meterRegistry;
    private ReserveTimeoutWorker reserveTimeoutWorker;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        Metrics.addRegistry(meterRegistry);
        when(txTemplate.execute(any())).thenAnswer(invocation -> {
            var callback = invocation.getArgument(0, org.springframework.transaction.support.TransactionCallback.class);
            return callback.doInTransaction(null);
        });
        reserveTimeoutWorker = new ReserveTimeoutWorker(orderReserveRepository, txTemplate, 100);
    }

    @AfterEach
    void tearDown() {
        Metrics.removeRegistry(meterRegistry);
        meterRegistry.close();
    }

    @Test
    void shouldReleaseStockWhenOrderExpires() {
        when(orderReserveRepository.findExpiredPendingOrders(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(100)))
            .thenReturn(List.of(new ExpiredPendingOrder(7L, 3L)));
        when(orderReserveRepository.markOrderExpired(org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.any(OffsetDateTime.class)))
            .thenReturn(true);

        reserveTimeoutWorker.releaseExpiredReserves();

        verify(orderReserveRepository).releaseReservedStock(3L);
        verify(orderReserveRepository).insertOrderEvent(
            org.mockito.ArgumentMatchers.eq(7L),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.eq("RESERVE_TIMEOUT"),
            org.mockito.ArgumentMatchers.isNull()
        );
        org.assertj.core.api.Assertions.assertThat(
            meterRegistry.get("foodrescue.orders.reserve.timeout.events")
                .tag("outcome", "released")
                .counter()
                .count()
        ).isEqualTo(1.0d);
    }

    @Test
    void shouldSkipReleaseWhenOrderAlreadyProcessed() {
        when(orderReserveRepository.findExpiredPendingOrders(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(100)))
            .thenReturn(List.of(new ExpiredPendingOrder(8L, 4L)));
        when(orderReserveRepository.markOrderExpired(org.mockito.ArgumentMatchers.eq(8L), org.mockito.ArgumentMatchers.any(OffsetDateTime.class)))
            .thenReturn(false);

        reserveTimeoutWorker.releaseExpiredReserves();

        verify(orderReserveRepository, never()).releaseReservedStock(4L);
        org.assertj.core.api.Assertions.assertThat(
            meterRegistry.get("foodrescue.orders.reserve.timeout.events")
                .tag("outcome", "skipped")
                .counter()
                .count()
        ).isEqualTo(1.0d);
    }
}
