package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderReserveRepository {

    long countRecentNoShowEvents(Long customerUserId, OffsetDateTime windowStart);

    OffsetDateTime findLatestNoShowEventAt(Long customerUserId);

    /**
     * Atomically counts recent no-show events and returns the latest no-show timestamp
     * in a single query to prevent race conditions between count check and timestamp lookup.
     */
    NoShowPenaltySnapshot findNoShowPenaltySnapshot(Long customerUserId, OffsetDateTime windowStart);

    Optional<ReservedOrderSnapshot> findSuccessfulReserveByIdempotencyKey(String idempotencyKey);

    boolean createReserveRequest(String idempotencyKey, Long customerUserId, Long batchId);

    boolean existsActiveOrderForCustomerAndBatch(Long customerUserId, Long batchId);

    boolean batchExists(Long batchId);

    boolean tryReserveStock(Long batchId, OffsetDateTime now);

    Optional<BatchPricingSnapshot> findBatchPricing(Long batchId);

    Long insertOrder(Long batchId,
                     Long customerUserId,
                     OrderStatus status,
                     BigDecimal unitPrice,
                     String currency,
                     OffsetDateTime reserveExpiresAt,
                     String pickupCode);

    void linkReserveRequestToOrder(String idempotencyKey, Long orderId);

    void insertOrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, String reason, Long actorUserId);

    List<ExpiredPendingOrder> findExpiredPendingOrders(OffsetDateTime now, int limit);

    boolean markOrderExpired(Long orderId, OffsetDateTime now);

    void releaseReservedStock(Long batchId);
}
