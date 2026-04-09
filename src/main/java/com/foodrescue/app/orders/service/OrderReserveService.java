package com.foodrescue.app.orders.service;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.repository.BatchPricingSnapshot;
import com.foodrescue.app.orders.repository.OrderReserveRepository;
import com.foodrescue.app.orders.repository.ReservedOrderSnapshot;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderReserveService {

    private static final Logger log = LoggerFactory.getLogger(OrderReserveService.class);

    private final OrderReserveRepository orderReserveRepository;
    private final long reserveTtlMinutes;
    private final long noShowWindowDays;
    private final int noShowThreshold;
    private final long noShowBlockHours;

    @Autowired
    public OrderReserveService(
        OrderReserveRepository orderReserveRepository,
        @Value("${orders.reserve.ttl-minutes:10}") long reserveTtlMinutes,
        @Value("${orders.reserve.security.no-show-window-days:30}") long noShowWindowDays,
        @Value("${orders.reserve.security.no-show-threshold:3}") int noShowThreshold,
        @Value("${orders.reserve.security.no-show-block-hours:24}") long noShowBlockHours
    ) {
        this.orderReserveRepository = orderReserveRepository;
        this.reserveTtlMinutes = reserveTtlMinutes;
        this.noShowWindowDays = Math.max(noShowWindowDays, 1L);
        this.noShowThreshold = Math.max(noShowThreshold, 1);
        this.noShowBlockHours = Math.max(noShowBlockHours, 1L);
    }

    OrderReserveService(OrderReserveRepository orderReserveRepository, long reserveTtlMinutes) {
        this(orderReserveRepository, reserveTtlMinutes, 30, 3, 24);
    }

    @Transactional
    public ReserveOrderResponse reserve(ReserveOrderCommand command) {
        Optional<ReservedOrderSnapshot> existing = orderReserveRepository.findSuccessfulReserveByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        OffsetDateTime now = OffsetDateTime.now();
        assertNoShowPenaltyNotActive(command.customerUserId(), now);

        if (orderReserveRepository.existsActiveOrderForCustomerAndBatch(command.customerUserId(), command.batchId())) {
            throw new ConflictException("Active order already exists for this batch");
        }

        boolean inserted = orderReserveRepository.createReserveRequest(
            command.idempotencyKey(),
            command.customerUserId(),
            command.batchId()
        );
        if (!inserted) {
            return orderReserveRepository.findSuccessfulReserveByIdempotencyKey(command.idempotencyKey())
                .map(this::toResponse)
                .orElseThrow(() -> new ConflictException("Idempotency key already used for an in-progress request"));
        }

        boolean reserved = orderReserveRepository.tryReserveStock(command.batchId(), now);
        if (!reserved) {
            if (!orderReserveRepository.batchExists(command.batchId())) {
                throw new ResourceNotFoundException("Batch not found: " + command.batchId());
            }
            throw new ConflictException("Batch is not available for reserve");
        }

        BatchPricingSnapshot pricing = orderReserveRepository.findBatchPricing(command.batchId())
            .orElseThrow(() -> new ResourceNotFoundException("Batch pricing not found: " + command.batchId()));

        OffsetDateTime reserveExpiresAt = now.plusMinutes(reserveTtlMinutes);
        Long orderId = orderReserveRepository.insertOrder(
            command.batchId(),
            command.customerUserId(),
            OrderStatus.PAYMENT_PENDING,
            pricing.salePrice(),
            pricing.currency(),
            reserveExpiresAt,
            generatePickupCode()
        );

        orderReserveRepository.insertOrderEvent(
            orderId,
            null,
            OrderStatus.PAYMENT_PENDING,
            "ORDER_RESERVED",
            command.customerUserId()
        );
        orderReserveRepository.linkReserveRequestToOrder(command.idempotencyKey(), orderId);
        log.info("Order reserved: orderId={}, batchId={}, customer={}", orderId, command.batchId(), command.customerUserId());

        return new ReserveOrderResponse(
            orderId,
            command.batchId(),
            command.customerUserId(),
            OrderStatus.PAYMENT_PENDING,
            pricing.salePrice(),
            pricing.currency(),
            reserveExpiresAt
        );
    }

    private void assertNoShowPenaltyNotActive(Long customerUserId, OffsetDateTime now) {
        OffsetDateTime windowStart = now.minusDays(noShowWindowDays);

        // Single atomic query to prevent race condition between count and timestamp lookups
        var snapshot = orderReserveRepository.findNoShowPenaltySnapshot(customerUserId, windowStart);

        if (snapshot.recentNoShowCount() < noShowThreshold) {
            return;
        }

        if (snapshot.latestNoShowAt() == null) {
            return;
        }

        OffsetDateTime blockedUntil = snapshot.latestNoShowAt().plusHours(noShowBlockHours);
        if (now.isBefore(blockedUntil)) {
            log.warn("Customer blocked due to no-show: userId={}, noShowCount={}, blockedUntil={}",
                    customerUserId, snapshot.recentNoShowCount(), blockedUntil);
            throw new ConflictException("Customer is temporarily blocked due to repeated no-show events");
        }
    }

    private ReserveOrderResponse toResponse(ReservedOrderSnapshot snapshot) {
        return new ReserveOrderResponse(
            snapshot.orderId(),
            snapshot.batchId(),
            snapshot.customerUserId(),
            snapshot.status(),
            snapshot.unitPrice(),
            snapshot.currency(),
            snapshot.reserveExpiresAt()
        );
    }

    private String generatePickupCode() {
        int value = ThreadLocalRandom.current().nextInt(0, 1_000_000);
        return String.format("%06d", value);
    }
}
