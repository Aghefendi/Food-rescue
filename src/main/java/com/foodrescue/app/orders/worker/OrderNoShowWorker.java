package com.foodrescue.app.orders.worker;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.repository.NoShowOrder;
import com.foodrescue.app.orders.repository.OrderLifecycleRepository;
import io.micrometer.core.instrument.Metrics;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@ConditionalOnProperty(prefix = "orders.redeem.no-show-worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderNoShowWorker {

    private static final Logger log = LoggerFactory.getLogger(OrderNoShowWorker.class);

    private static final int MAX_BATCH_SIZE = 500;

    private final OrderLifecycleRepository orderLifecycleRepository;
    private final TransactionTemplate txTemplate;
    private final long pickupGraceMinutes;
    private final int workerBatchSize;

    public OrderNoShowWorker(
        OrderLifecycleRepository orderLifecycleRepository,
        TransactionTemplate txTemplate,
        @Value("${orders.redeem.grace-minutes:30}") long pickupGraceMinutes,
        @Value("${orders.redeem.no-show-worker-batch-size:100}") int workerBatchSize
    ) {
        this.orderLifecycleRepository = orderLifecycleRepository;
        this.txTemplate = txTemplate;
        this.pickupGraceMinutes = pickupGraceMinutes;
        this.workerBatchSize = Math.min(Math.max(workerBatchSize, 1), MAX_BATCH_SIZE);
    }

    @Scheduled(fixedDelayString = "${orders.redeem.no-show-worker-delay-ms:60000}")
    @SchedulerLock(name = "detectNoShows", lockAtLeastFor = "30s", lockAtMostFor = "5m")
    public void markNoShowOrdersAsExpired() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime graceBoundary = now.minusMinutes(pickupGraceMinutes);

        List<NoShowOrder> noShowOrders = orderLifecycleRepository.findNoShowCandidates(graceBoundary, workerBatchSize);

        if (noShowOrders.isEmpty()) {
            return;
        }

        int expired = 0;
        int skipped = 0;
        int failed = 0;

        for (NoShowOrder noShowOrder : noShowOrders) {
            try {
                Boolean result = txTemplate.execute(status -> {
                    boolean marked = orderLifecycleRepository.markOrderNoShow(noShowOrder.orderId(), now);
                    if (!marked) {
                        return false;
                    }
                    orderLifecycleRepository.markBatchAsNoShow(noShowOrder.batchId());
                    orderLifecycleRepository.insertOrderEvent(
                        noShowOrder.orderId(),
                        OrderStatus.PAID_RESERVED,
                        OrderStatus.EXPIRED,
                        "NO_SHOW_TIMEOUT"
                    );
                    return true;
                });

                if (Boolean.TRUE.equals(result)) {
                    expired++;
                    Metrics.counter("foodrescue.orders.no_show.events", "outcome", "expired").increment();
                } else {
                    skipped++;
                    Metrics.counter("foodrescue.orders.no_show.events", "outcome", "skipped").increment();
                }
            } catch (Exception ex) {
                failed++;
                Metrics.counter("foodrescue.orders.no_show.events", "outcome", "failed").increment();
                log.error("Failed to mark no-show for orderId={}, batchId={}", noShowOrder.orderId(), noShowOrder.batchId(), ex);
            }
        }

        log.info("No-show sweep: found={}, expired={}, skipped={}, failed={}", noShowOrders.size(), expired, skipped, failed);
    }
}
