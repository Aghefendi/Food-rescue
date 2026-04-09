package com.foodrescue.app.orders.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ActiveOrderResponse;
import com.foodrescue.app.orders.dto.AdminRefundOrderResponse;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.dto.MerchantDailySalesSummaryResponse;
import com.foodrescue.app.orders.dto.MerchantOrderResponse;
import com.foodrescue.app.orders.dto.OrderHistoryResponse;
import com.foodrescue.app.orders.dto.RedeemOrderResponse;
import com.foodrescue.app.orders.repository.ActiveOrderView;
import com.foodrescue.app.orders.repository.CustomerCancelCandidate;
import com.foodrescue.app.orders.repository.MerchantDailySalesSummaryView;
import com.foodrescue.app.orders.repository.OrderLifecycleRepository;
import com.foodrescue.app.orders.repository.RedeemCandidate;
import com.foodrescue.app.orders.repository.RefundCandidate;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(OrderLifecycleService.class);

    private static final Set<OrderStatus> REFUNDABLE_STATUSES = Set.of(
        OrderStatus.PAID_RESERVED,
        OrderStatus.REDEEMED,
        OrderStatus.EXPIRED,
        OrderStatus.CANCELLED
    );

    private final OrderLifecycleRepository orderLifecycleRepository;
    private final OrderQrTokenService orderQrTokenService;
    private final long pickupGraceMinutes;
    private final int redeemMaxAttempts;
    private final long redeemCooldownMinutes;
    private final Cache<String, RedeemAttemptState> redeemAttemptCache;

    @Autowired
    public OrderLifecycleService(
        OrderLifecycleRepository orderLifecycleRepository,
        OrderQrTokenService orderQrTokenService,
        @Value("${orders.redeem.grace-minutes:30}") long pickupGraceMinutes,
        @Value("${orders.redeem.security.max-attempts:5}") int redeemMaxAttempts,
        @Value("${orders.redeem.security.cooldown-minutes:10}") long redeemCooldownMinutes,
        @Value("${orders.redeem.security.max-keys:10000}") long redeemMaxKeys
    ) {
        this(
            orderLifecycleRepository,
            orderQrTokenService,
            pickupGraceMinutes,
            redeemMaxAttempts,
            redeemCooldownMinutes,
            Caffeine.newBuilder()
                .maximumSize(Math.max(redeemMaxKeys, 100L))
                .expireAfterAccess(Duration.ofMinutes(Math.max(redeemCooldownMinutes * 3, 30)))
                .build()
        );
    }

    OrderLifecycleService(
        OrderLifecycleRepository orderLifecycleRepository,
        OrderQrTokenService orderQrTokenService,
        long pickupGraceMinutes,
        int redeemMaxAttempts,
        long redeemCooldownMinutes,
        Cache<String, RedeemAttemptState> redeemAttemptCache
    ) {
        this.orderLifecycleRepository = orderLifecycleRepository;
        this.orderQrTokenService = orderQrTokenService;
        this.pickupGraceMinutes = pickupGraceMinutes;
        this.redeemMaxAttempts = Math.max(redeemMaxAttempts, 1);
        this.redeemCooldownMinutes = Math.max(redeemCooldownMinutes, 1);
        this.redeemAttemptCache = redeemAttemptCache;
    }

    @Transactional(readOnly = true)
    public List<ActiveOrderResponse> getActiveOrders(Long customerUserId) {
        OffsetDateTime now = OffsetDateTime.now();
        return orderLifecycleRepository.findActiveOrdersByCustomer(customerUserId).stream()
            .filter(order -> !now.isAfter(order.pickupEndAt().plusMinutes(pickupGraceMinutes)))
            .map(order -> toActiveOrderResponse(order, order.pickupEndAt().plusMinutes(pickupGraceMinutes)))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderHistoryResponse> getOrderHistory(Long customerUserId) {
        return orderLifecycleRepository.findHistoryOrdersByCustomer(customerUserId).stream()
            .map(order -> new OrderHistoryResponse(
                order.orderId(),
                order.batchId(),
                order.storeId(),
                order.status(),
                order.unitPrice(),
                order.currency(),
                order.createdAt(),
                order.redeemedAt(),
                order.cancelledAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<MerchantOrderResponse> getMerchantOrders(Long storeId) {
        return orderLifecycleRepository.findMerchantOrders(storeId).stream()
            .map(order -> new MerchantOrderResponse(
                order.orderId(),
                order.batchId(),
                order.storeId(),
                order.customerUserId(),
                order.status(),
                order.unitPrice(),
                order.currency(),
                order.pickupStartAt(),
                order.pickupEndAt(),
                order.createdAt(),
                order.redeemedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<MerchantDailySalesSummaryResponse> getDailySalesSummary(
        Long storeId,
        LocalDate fromDate,
        LocalDate toDate
    ) {
        LocalDate effectiveTo = toDate == null ? LocalDate.now() : toDate;
        LocalDate effectiveFrom = fromDate == null ? effectiveTo.minusDays(6) : fromDate;
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new ConflictException("fromDate cannot be after toDate");
        }
        if (ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) > 90) {
            throw new ConflictException("Date range cannot exceed 90 days");
        }

        return orderLifecycleRepository.findDailySalesSummary(storeId, effectiveFrom, effectiveTo).stream()
            .map(this::toMerchantDailySalesSummaryResponse)
            .toList();
    }

    @Transactional
    public CancelOrderResponse cancelOrder(Long orderId, Long customerUserId) {
        CustomerCancelCandidate candidate = orderLifecycleRepository.findCustomerCancelCandidate(orderId, customerUserId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found for customer: " + orderId));

        if (candidate.status() == OrderStatus.CANCELLED) {
            OffsetDateTime cancelledAt = candidate.cancelledAt() == null ? OffsetDateTime.now() : candidate.cancelledAt();
            return new CancelOrderResponse(orderId, OrderStatus.CANCELLED, OrderStatus.CANCELLED, cancelledAt);
        }

        if (candidate.status() != OrderStatus.PAID_RESERVED) {
            throw new ConflictException("Order is not cancellable in status: " + candidate.status());
        }

        OffsetDateTime now = OffsetDateTime.now();
        if (!now.isBefore(candidate.pickupStartAt())) {
            throw new ConflictException("Order cannot be cancelled after pickup window starts");
        }

        boolean cancelled = orderLifecycleRepository.cancelOrderByCustomer(orderId, now);
        if (!cancelled) {
            throw new ConflictException("Order is already cancelled or not cancellable: " + orderId);
        }

        orderLifecycleRepository.markBatchAsRefundedFromReserve(candidate.batchId());
        orderLifecycleRepository.insertOrderEvent(
            orderId,
            OrderStatus.PAID_RESERVED,
            OrderStatus.CANCELLED,
            "CUSTOMER_CANCELLED"
        );

        log.info("Order cancelled: orderId={}, customer={}", orderId, customerUserId);
        return new CancelOrderResponse(orderId, OrderStatus.PAID_RESERVED, OrderStatus.CANCELLED, now);
    }

    @Transactional
    public RedeemOrderResponse redeem(Long orderId, RedeemOrderCommand command) {
        RedeemCandidate candidate = orderLifecycleRepository.findRedeemCandidate(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (!candidate.storeId().equals(command.storeId())) {
            throw new ConflictException("Order does not belong to store: " + command.storeId());
        }

        if (candidate.status() != OrderStatus.PAID_RESERVED) {
            throw new ConflictException("Order is not redeemable in status: " + candidate.status());
        }

        String attemptKey = buildRedeemAttemptKey(orderId, command.storeId());
        OffsetDateTime now = OffsetDateTime.now();

        if (isRedeemLocked(attemptKey, now)) {
            throw new ConflictException("Too many invalid pickup attempts. Please retry later");
        }

        if (now.isBefore(candidate.pickupStartAt())) {
            throw new ConflictException("Pickup window has not started yet");
        }

        OffsetDateTime graceEnd = candidate.pickupEndAt().plusMinutes(pickupGraceMinutes);
        if (now.isAfter(graceEnd)) {
            throw new ConflictException("Pickup window is closed for redeem");
        }

        String resolvedPickupCode;
        try {
            resolvedPickupCode = resolvePickupCode(orderId, command);
        } catch (ConflictException ex) {
            registerFailedRedeemAttempt(attemptKey, now);
            if (isRedeemLocked(attemptKey, now)) {
                throw new ConflictException("Too many invalid pickup attempts. Please retry later");
            }
            throw ex;
        }

        if (!candidate.pickupCode().equals(resolvedPickupCode)) {
            log.warn("Failed redeem attempt: orderId={}, storeId={}", orderId, command.storeId());
            registerFailedRedeemAttempt(attemptKey, now);
            if (isRedeemLocked(attemptKey, now)) {
                throw new ConflictException("Too many invalid pickup attempts. Please retry later");
            }
            throw new ConflictException("Invalid pickup credential");
        }

        boolean redeemed = orderLifecycleRepository.redeemOrder(orderId, resolvedPickupCode, now);
        if (!redeemed) {
            throw new ConflictException("Order already redeemed or not redeemable");
        }

        orderLifecycleRepository.markBatchAsRedeemed(candidate.batchId());
        orderLifecycleRepository.insertOrderEvent(
            orderId,
            OrderStatus.PAID_RESERVED,
            OrderStatus.REDEEMED,
            "ORDER_REDEEMED"
        );

        redeemAttemptCache.invalidate(attemptKey);
        log.info("Order redeemed: orderId={}, storeId={}", orderId, candidate.storeId());

        return new RedeemOrderResponse(orderId, candidate.storeId(), OrderStatus.REDEEMED, now);
    }

    @Transactional
    public AdminRefundOrderResponse refund(Long orderId, String reason) {
        RefundCandidate candidate = orderLifecycleRepository.findRefundCandidate(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if ("REFUNDED".equalsIgnoreCase(candidate.refundStatus()) || candidate.status() == OrderStatus.REFUNDED) {
            throw new ConflictException("Order is already refunded: " + orderId);
        }

        if (!REFUNDABLE_STATUSES.contains(candidate.status())) {
            throw new ConflictException("Order cannot be refunded in status: " + candidate.status());
        }

        OffsetDateTime now = OffsetDateTime.now();
        boolean refunded = orderLifecycleRepository.markOrderRefunded(orderId, now);
        if (!refunded) {
            throw new ConflictException("Order is already refunded or not refundable: " + orderId);
        }

        if (candidate.status() == OrderStatus.PAID_RESERVED) {
            orderLifecycleRepository.markBatchAsRefundedFromReserve(candidate.batchId());
        }

        String normalizedReason = normalizeRefundReason(reason);
        orderLifecycleRepository.insertOrderEvent(
            orderId,
            candidate.status(),
            OrderStatus.REFUNDED,
            normalizedReason
        );

        log.info("Order refunded: orderId={}, fromStatus={}, reason={}", orderId, candidate.status(), normalizedReason);
        return new AdminRefundOrderResponse(
            orderId,
            candidate.status(),
            OrderStatus.REFUNDED,
            "REFUNDED",
            normalizedReason,
            now
        );
    }

    private ActiveOrderResponse toActiveOrderResponse(ActiveOrderView order, OffsetDateTime pickupGraceEndsAt) {
        return new ActiveOrderResponse(
            order.orderId(),
            order.batchId(),
            order.storeId(),
            order.status(),
            order.unitPrice(),
            order.currency(),
            order.pickupStartAt(),
            order.pickupEndAt(),
            pickupGraceEndsAt,
            order.pickupCode(),
            orderQrTokenService.generateToken(order.orderId(), order.pickupCode())
        );
    }

    private String resolvePickupCode(Long orderId, RedeemOrderCommand command) {
        String pickupCode = normalize(command.pickupCode());
        String pickupQrToken = normalize(command.pickupQrToken());

        if (pickupCode == null && pickupQrToken == null) {
            throw new ConflictException("Either pickupCode or pickupQrToken must be provided");
        }

        if (pickupQrToken == null) {
            return pickupCode;
        }

        OrderQrTokenPayload payload = orderQrTokenService.parseAndVerify(pickupQrToken);
        if (!payload.orderId().equals(orderId)) {
            throw new ConflictException("Pickup QR token does not match order");
        }

        if (pickupCode != null && !pickupCode.equals(payload.pickupCode())) {
            throw new ConflictException("Pickup code and QR token do not match");
        }

        return payload.pickupCode();
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeRefundReason(String reason) {
        String normalized = normalize(reason);
        if (normalized == null) {
            return "ADMIN_REFUND";
        }
        return normalized;
    }

    private MerchantDailySalesSummaryResponse toMerchantDailySalesSummaryResponse(MerchantDailySalesSummaryView view) {
        BigDecimal grossRevenue = defaultMoney(view.grossRevenue());
        BigDecimal refundedRevenue = defaultMoney(view.refundedRevenue());
        return new MerchantDailySalesSummaryResponse(
            view.summaryDate(),
            view.totalOrders(),
            view.redeemedOrders(),
            view.cancelledOrExpiredOrders(),
            view.refundedOrders(),
            grossRevenue,
            refundedRevenue,
            grossRevenue.subtract(refundedRevenue)
        );
    }

    private BigDecimal defaultMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String buildRedeemAttemptKey(Long orderId, Long storeId) {
        return storeId + ":" + orderId;
    }

    private boolean isRedeemLocked(String key, OffsetDateTime now) {
        RedeemAttemptState state = redeemAttemptCache.getIfPresent(key);
        if (state == null) {
            return false;
        }

        synchronized (state) {
            if (state.lockedUntil == null) {
                return false;
            }

            if (now.isBefore(state.lockedUntil)) {
                return true;
            }

            state.failedAttempts = 0;
            state.lockedUntil = null;
            return false;
        }
    }

    private void registerFailedRedeemAttempt(String key, OffsetDateTime now) {
        RedeemAttemptState state = redeemAttemptCache.get(key, ignored -> new RedeemAttemptState());

        synchronized (state) {
            if (state.lockedUntil != null && now.isBefore(state.lockedUntil)) {
                return;
            }

            if (state.lockedUntil != null) {
                state.failedAttempts = 0;
                state.lockedUntil = null;
            }

            state.failedAttempts++;
            if (state.failedAttempts >= redeemMaxAttempts) {
                state.lockedUntil = now.plusMinutes(redeemCooldownMinutes);
            }
        }
    }

    private static final class RedeemAttemptState {
        private int failedAttempts;
        private OffsetDateTime lockedUntil;
    }
}
