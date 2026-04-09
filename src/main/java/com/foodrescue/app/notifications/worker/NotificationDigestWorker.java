package com.foodrescue.app.notifications.worker;

import com.foodrescue.app.notifications.service.NotificationDispatchService;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "notifications.digest", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotificationDigestWorker {

    private static final Logger log = LoggerFactory.getLogger(NotificationDigestWorker.class);

    private final NotificationDispatchService notificationDispatchService;
    private final int batchSize;

    public NotificationDigestWorker(
        NotificationDispatchService notificationDispatchService,
        @Value("${notifications.digest.batch-size:100}") int batchSize
    ) {
        this.notificationDispatchService = notificationDispatchService;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${notifications.digest.delay-ms:3600000}")
    @SchedulerLock(name = "enqueueDigestNotifications", lockAtLeastFor = "30s", lockAtMostFor = "10m")
    public void enqueueDigestJobs() {
        try {
            int enqueued = notificationDispatchService.enqueueDigestNotifications(batchSize);
            log.info("Digest sweep: enqueued={}", enqueued);
            Metrics.counter("foodrescue.notifications.digest.runs", "outcome", "scheduled").increment();
        } catch (Exception ex) {
            log.error("Digest sweep failed", ex);
            Metrics.counter("foodrescue.notifications.digest.runs", "outcome", "failed").increment();
        }
    }
}
