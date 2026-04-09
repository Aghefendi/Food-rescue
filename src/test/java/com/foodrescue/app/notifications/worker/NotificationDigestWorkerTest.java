package com.foodrescue.app.notifications.worker;

import static org.mockito.Mockito.verify;

import com.foodrescue.app.notifications.service.NotificationDispatchService;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationDigestWorkerTest {

    @Mock
    private NotificationDispatchService notificationDispatchService;

    private SimpleMeterRegistry meterRegistry;
    private NotificationDigestWorker notificationDigestWorker;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        Metrics.addRegistry(meterRegistry);
        notificationDigestWorker = new NotificationDigestWorker(notificationDispatchService, 100);
    }

    @AfterEach
    void tearDown() {
        Metrics.removeRegistry(meterRegistry);
        meterRegistry.close();
    }

    @Test
    void shouldEnqueueDigestJobs() {
        notificationDigestWorker.enqueueDigestJobs();

        verify(notificationDispatchService).enqueueDigestNotifications(100);
        org.assertj.core.api.Assertions.assertThat(
            meterRegistry.get("foodrescue.notifications.digest.runs")
                .tag("outcome", "scheduled")
                .counter()
                .count()
        ).isEqualTo(1.0d);
    }
}
