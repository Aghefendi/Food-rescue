package com.foodrescue.app.orders.worker;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.repository.ExpiredPendingOrder;
import com.foodrescue.app.orders.repository.OrderReserveRepository;
import io.micrometer.core.instrument.Metrics;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@ConditionalOnProperty(prefix = "orders.reserve.timeout-worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReserveTimeoutWorker {

    private static final Logger log = LoggerFactory.getLogger(ReserveTimeoutWorker.class);

    private static final int MAX_BATCH_SIZE = 500;

    private final OrderReserveRepository orderReserveRepository;
    private final TransactionTemplate txTemplate;
    private final int workerBatchSize;

    public ReserveTimeoutWorker(
        OrderReserveRepository orderReserveRepository,
        TransactionTemplate txTemplate,
        @Value("${orders.reserve.timeout-worker-batch-size:100}") int workerBatchSize
    ) {
        this.orderReserveRepository = orderReserveRepository;
        this.txTemplate = txTemplate;
        this.workerBatchSize = Math.min(Math.max(workerBatchSize, 1), MAX_BATCH_SIZE);
    }

    @Scheduled(fixedDelayString = "${orders.reserve.timeout-worker-delay-ms:60000}")
    @SchedulerLock(name = "releaseExpiredReserves", lockAtLeastFor = "30s", lockAtMostFor = "5m")
    public void releaseExpiredReserves() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<ExpiredPendingOrder> expiredOrders = orderReserveRepository.findExpiredPendingOrders(now, workerBatchSize);

        if (expiredOrders.isEmpty()) {
            return;
        }

        int released = 0;
        int skipped = 0;
        int failed = 0;

        for (ExpiredPendingOrder expiredOrder : expiredOrders) {
            try {
                Boolean result = txTemplate.execute(status -> {
                    boolean expired = orderReserveRepository.markOrderExpired(expiredOrder.orderId(), now);
                    if (!expired) {
                        return false;
                    }
                    orderReserveRepository.releaseReservedStock(expiredOrder.batchId());
                    orderReserveRepository.insertOrderEvent(
                        expiredOrder.orderId(),
                        OrderStatus.PAYMENT_PENDING,
                        OrderStatus.EXPIRED,
                        "RESERVE_TIMEOUT",
                        null
                    );
                    return true;
                });

                if (Boolean.TRUE.equals(result)) {
                    released++;
                    Metrics.counter("foodrescue.orders.reserve.timeout.events", "outcome", "released").increment();
                } else {
                    skipped++;
                    Metrics.counter("foodrescue.orders.reserve.timeout.events", "outcome", "skipped").increment();
                }
            } catch (Exception ex) {
                failed++;
                Metrics.counter("foodrescue.orders.reserve.timeout.events", "outcome", "failed").increment();
                log.error("Failed to expire reserve for orderId={}, batchId={}", expiredOrder.orderId(), expiredOrder.batchId(), ex);
            }
        }

        log.info("Reserve timeout sweep: found={}, released={}, skipped={}, failed={}", expiredOrders.size(), released, skipped, failed);
    }
}
