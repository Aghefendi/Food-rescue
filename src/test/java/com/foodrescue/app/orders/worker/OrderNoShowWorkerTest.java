package com.foodrescue.app.orders.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.orders.repository.NoShowOrder;
import com.foodrescue.app.orders.repository.OrderLifecycleRepository;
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

@ExtendWith(MockitoExtension.class)
class OrderNoShowWorkerTest {

    @Mock
    private OrderLifecycleRepository orderLifecycleRepository;

    @Mock
    private TransactionTemplate txTemplate;

    private SimpleMeterRegistry meterRegistry;
    private OrderNoShowWorker orderNoShowWorker;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        Metrics.addRegistry(meterRegistry);
        when(txTemplate.execute(any())).thenAnswer(invocation -> {
            var callback = invocation.getArgument(0, org.springframework.transaction.support.TransactionCallback.class);
            return callback.doInTransaction(null);
        });
        orderNoShowWorker = new OrderNoShowWorker(orderLifecycleRepository, txTemplate, 30, 100);
    }

    @AfterEach
    void tearDown() {
        Metrics.removeRegistry(meterRegistry);
        meterRegistry.close();
    }

    @Test
    void shouldMarkNoShowOrdersAsExpired() {
        when(orderLifecycleRepository.findNoShowCandidates(any(OffsetDateTime.class), eq(100)))
            .thenReturn(List.of(new NoShowOrder(7L, 3L)));
        when(orderLifecycleRepository.markOrderNoShow(eq(7L), any(OffsetDateTime.class)))
            .thenReturn(true);

        orderNoShowWorker.markNoShowOrdersAsExpired();

        verify(orderLifecycleRepository).markBatchAsNoShow(3L);
        verify(orderLifecycleRepository).insertOrderEvent(
            eq(7L),
            any(),
            any(),
            eq("NO_SHOW_TIMEOUT")
        );
        org.assertj.core.api.Assertions.assertThat(
            meterRegistry.get("foodrescue.orders.no_show.events")
                .tag("outcome", "expired")
                .counter()
                .count()
        ).isEqualTo(1.0d);
    }

    @Test
    void shouldSkipNoShowWhenOrderAlreadyProcessed() {
        when(orderLifecycleRepository.findNoShowCandidates(any(OffsetDateTime.class), eq(100)))
            .thenReturn(List.of(new NoShowOrder(9L, 4L)));
        when(orderLifecycleRepository.markOrderNoShow(eq(9L), any(OffsetDateTime.class)))
            .thenReturn(false);

        orderNoShowWorker.markNoShowOrdersAsExpired();

        verify(orderLifecycleRepository, never()).markBatchAsNoShow(4L);
        org.assertj.core.api.Assertions.assertThat(
            meterRegistry.get("foodrescue.orders.no_show.events")
                .tag("outcome", "skipped")
                .counter()
                .count()
        ).isEqualTo(1.0d);
    }
}
