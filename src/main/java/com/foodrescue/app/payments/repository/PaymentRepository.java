package com.foodrescue.app.payments.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

    Optional<OrderPaymentSnapshot> findOrderSnapshot(Long orderId);

    Optional<OrderPaymentSnapshot> findOrderSnapshotForUpdate(Long orderId);

    Optional<PaymentAttemptSnapshot> findAttemptByIdempotencyKey(String idempotencyKey);

    Long insertPaymentAttempt(Long orderId,
                              String provider,
                              String idempotencyKey,
                              PaymentAttemptStatus status,
                              BigDecimal amount,
                              String currency,
                              OffsetDateTime createdAt);

    boolean finalizeAttempt(Long paymentAttemptId,
                            PaymentAttemptStatus targetStatus,
                            String providerReference,
                            String rawCallbackPayload,
                            OffsetDateTime finalizedAt);

    boolean markOrderAsPaidReserved(Long orderId);

    boolean cancelOrderForFailedPayment(Long orderId, OffsetDateTime cancelledAt);

    void releaseReservedStock(Long batchId);

    void insertOrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, String reason);

    Optional<OrderStatus> findOrderStatus(Long orderId);

    List<PaymentWebhookRecordSnapshot> findLatestWebhookRecords(int limit);
}
