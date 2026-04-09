package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderLifecycleRepository {

    List<ActiveOrderView> findActiveOrdersByCustomer(Long customerUserId);

    List<OrderHistoryView> findHistoryOrdersByCustomer(Long customerUserId);

    List<MerchantOrderView> findMerchantOrders(Long storeId);

    List<MerchantDailySalesSummaryView> findDailySalesSummary(Long storeId, LocalDate fromDate, LocalDate toDate);

    Optional<RedeemCandidate> findRedeemCandidate(Long orderId);

    Optional<CustomerCancelCandidate> findCustomerCancelCandidate(Long orderId, Long customerUserId);

    Optional<RefundCandidate> findRefundCandidate(Long orderId);

    boolean cancelOrderByCustomer(Long orderId, OffsetDateTime cancelledAt);

    boolean redeemOrder(Long orderId, String pickupCode, OffsetDateTime redeemedAt);

    boolean markOrderRefunded(Long orderId, OffsetDateTime refundedAt);

    void markBatchAsRefundedFromReserve(Long batchId);

    void markBatchAsRedeemed(Long batchId);

    List<NoShowOrder> findNoShowCandidates(OffsetDateTime graceBoundary, int limit);

    boolean markOrderNoShow(Long orderId, OffsetDateTime now);

    void markBatchAsNoShow(Long batchId);

    void insertOrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, String reason);
}
