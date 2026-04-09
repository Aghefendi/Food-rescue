package com.foodrescue.app.payments.service;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import com.foodrescue.app.payments.dto.IyzicoCallbackResponse;
import com.foodrescue.app.payments.dto.PaymentInitResponse;
import com.foodrescue.app.payments.repository.OrderPaymentSnapshot;
import com.foodrescue.app.payments.repository.PaymentAttemptSnapshot;
import com.foodrescue.app.payments.repository.PaymentRepository;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URLEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IyzicoPaymentService {

    private static final Logger log = LoggerFactory.getLogger(IyzicoPaymentService.class);
    private static final String PROVIDER_NAME = "IYZICO";

    private final PaymentRepository paymentRepository;
    private final IyzicoSignatureService signatureService;
    private final String checkoutBaseUrl;
    private final MeterRegistry meterRegistry;

    @Autowired
    public IyzicoPaymentService(
        PaymentRepository paymentRepository,
        IyzicoSignatureService signatureService,
        @Value("${payments.iyzico.checkout-base-url:https://sandbox.iyzico.local/checkout}") String checkoutBaseUrl,
        MeterRegistry meterRegistry
    ) {
        this.paymentRepository = paymentRepository;
        this.signatureService = signatureService;
        this.checkoutBaseUrl = checkoutBaseUrl;
        this.meterRegistry = meterRegistry;
    }

    IyzicoPaymentService(
        PaymentRepository paymentRepository,
        IyzicoSignatureService signatureService,
        String checkoutBaseUrl
    ) {
        this(paymentRepository, signatureService, checkoutBaseUrl, new SimpleMeterRegistry());
    }

    @Transactional
    public PaymentInitResponse initPayment(InitPaymentCommand command) {
        Optional<PaymentAttemptSnapshot> existingAttempt = paymentRepository.findAttemptByIdempotencyKey(command.idempotencyKey());
        if (existingAttempt.isPresent()) {
            PaymentAttemptSnapshot existing = existingAttempt.get();
            if (!existing.orderId().equals(command.orderId())) {
                recordInitMetric("conflict_other_order");
                throw new ConflictException("Idempotency key already used for another order");
            }

            OrderPaymentSnapshot existingOrder = paymentRepository.findOrderSnapshot(existing.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + existing.orderId()));
            log.info("Payment init replay: orderId={}", existing.orderId());
            recordInitMetric("replay");
            return toInitResponse(existing, existingOrder.reserveExpiresAt());
        }

        OffsetDateTime now = OffsetDateTime.now();
        OrderPaymentSnapshot order = paymentRepository.findOrderSnapshot(command.orderId())
            .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + command.orderId()));

        if (!order.customerUserId().equals(command.customerUserId())) {
            throw new ConflictException("Order does not belong to customer: " + command.customerUserId());
        }
        if (order.status() != OrderStatus.PAYMENT_PENDING) {
            throw new ConflictException("Order is not in PAYMENT_PENDING state");
        }
        if (order.reserveExpiresAt() != null && !order.reserveExpiresAt().isAfter(now)) {
            throw new ConflictException("Reserve already expired for order: " + order.orderId());
        }

        try {
            Long paymentAttemptId = paymentRepository.insertPaymentAttempt(
                order.orderId(),
                PROVIDER_NAME,
                command.idempotencyKey(),
                PaymentAttemptStatus.INITIATED,
                order.unitPrice(),
                order.currency(),
                now
            );

            PaymentAttemptSnapshot created = paymentRepository.findAttemptByIdempotencyKey(command.idempotencyKey())
                .orElse(new PaymentAttemptSnapshot(
                    paymentAttemptId,
                    order.orderId(),
                    PROVIDER_NAME,
                    null,
                    command.idempotencyKey(),
                    PaymentAttemptStatus.INITIATED,
                    order.unitPrice(),
                    order.currency(),
                    now,
                    null
                ));

            log.info("Payment initiated: orderId={}, attemptId={}, customer={}", order.orderId(), created.paymentAttemptId(), command.customerUserId());
            recordInitMetric("created");
            return toInitResponse(created, order.reserveExpiresAt());
        } catch (DuplicateKeyException ex) {
            PaymentAttemptSnapshot duplicated = paymentRepository.findAttemptByIdempotencyKey(command.idempotencyKey())
                .orElseThrow(() -> new ConflictException("Idempotency key already used"));
            if (!duplicated.orderId().equals(command.orderId())) {
                recordInitMetric("conflict_other_order");
                throw new ConflictException("Idempotency key already used for another order");
            }
            recordInitMetric("replay_race");
            return toInitResponse(duplicated, order.reserveExpiresAt());
        }
    }

    @Transactional
    public IyzicoCallbackResponse processCallback(ProcessPaymentCallbackCommand command) {
        if (!signatureService.verify(command)) {
            log.warn("Invalid callback signature: orderId={}", command.orderId());
            recordCallbackMetric(command.status(), false, "invalid_signature");
            throw new UnauthorizedException("Invalid iyzico callback signature");
        }

        PaymentAttemptSnapshot attempt = paymentRepository.findAttemptByIdempotencyKey(command.idempotencyKey())
            .orElseThrow(() -> new ResourceNotFoundException("Payment attempt not found"));

        if (!attempt.orderId().equals(command.orderId())) {
            recordCallbackMetric(command.status(), false, "order_mismatch");
            throw new ConflictException("Order mismatch for payment callback");
        }

        if (attempt.status() != PaymentAttemptStatus.INITIATED) {
            OrderStatus currentOrderStatus = paymentRepository.findOrderStatus(attempt.orderId())
                .orElse(OrderStatus.PAYMENT_PENDING);
            recordCallbackMetric(command.status(), false, "already_finalized");
            return new IyzicoCallbackResponse(
                attempt.orderId(),
                currentOrderStatus,
                attempt.status(),
                false
            );
        }

        // Lock order row to prevent race with timeout/cancel workers
        OrderPaymentSnapshot order = paymentRepository.findOrderSnapshotForUpdate(attempt.orderId())
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        PaymentAttemptStatus targetStatus = command.status() == IyzicoCallbackStatus.SUCCESS
            ? PaymentAttemptStatus.SUCCESS
            : PaymentAttemptStatus.FAILED;

        // If order already left PAYMENT_PENDING, don't finalize payment as SUCCESS
        if (command.status() == IyzicoCallbackStatus.SUCCESS && order.status() != OrderStatus.PAYMENT_PENDING) {
            log.warn("Payment callback SUCCESS but order already in state {}: orderId={}", order.status(), order.orderId());
            recordCallbackMetric(command.status(), false, "order_state_conflict");
            return new IyzicoCallbackResponse(
                order.orderId(),
                order.status(),
                attempt.status(),
                false
            );
        }

        boolean finalized;
        try {
            finalized = paymentRepository.finalizeAttempt(
                attempt.paymentAttemptId(),
                targetStatus,
                command.providerReference(),
                command.rawPayload() == null ? "" : command.rawPayload(),
                OffsetDateTime.now()
            );
        } catch (DuplicateKeyException ex) {
            recordCallbackMetric(command.status(), false, "duplicate_provider_reference");
            throw new ConflictException("Provider reference already processed");
        }

        if (!finalized) {
            PaymentAttemptStatus latestStatus = paymentRepository.findAttemptByIdempotencyKey(command.idempotencyKey())
                .map(PaymentAttemptSnapshot::status)
                .orElse(targetStatus);
            recordCallbackMetric(command.status(), false, "finalize_noop");
            return new IyzicoCallbackResponse(
                attempt.orderId(),
                order.status(),
                latestStatus,
                false
            );
        }

        if (command.status() == IyzicoCallbackStatus.SUCCESS) {
            boolean orderPaid = paymentRepository.markOrderAsPaidReserved(attempt.orderId());
            if (orderPaid) {
                paymentRepository.insertOrderEvent(
                    attempt.orderId(),
                    OrderStatus.PAYMENT_PENDING,
                    OrderStatus.PAID_RESERVED,
                    "PAYMENT_CONFIRMED"
                );
            } else {
                // Should not happen since we locked the row and checked status above
                log.error("Payment finalized as SUCCESS but order transition failed: orderId={}", attempt.orderId());
            }

            OrderStatus currentOrderStatus = paymentRepository.findOrderStatus(attempt.orderId())
                .orElse(OrderStatus.PAID_RESERVED);
            log.info("Payment confirmed: orderId={}, provider={}", attempt.orderId(), PROVIDER_NAME);
            recordCallbackMetric(command.status(), true, "applied");
            return new IyzicoCallbackResponse(
                attempt.orderId(),
                currentOrderStatus,
                PaymentAttemptStatus.SUCCESS,
                true
            );
        }

        boolean cancelled = paymentRepository.cancelOrderForFailedPayment(order.orderId(), OffsetDateTime.now());
        if (cancelled) {
            paymentRepository.releaseReservedStock(order.batchId());
            paymentRepository.insertOrderEvent(
                order.orderId(),
                OrderStatus.PAYMENT_PENDING,
                OrderStatus.CANCELLED,
                "PAYMENT_FAILED"
            );
        }

        log.warn("Payment failed: orderId={}, provider={}", order.orderId(), PROVIDER_NAME);
        OrderStatus currentOrderStatus = paymentRepository.findOrderStatus(order.orderId())
            .orElse(OrderStatus.CANCELLED);
        recordCallbackMetric(command.status(), true, "applied");
        return new IyzicoCallbackResponse(
            order.orderId(),
            currentOrderStatus,
            PaymentAttemptStatus.FAILED,
            true
        );
    }

    private PaymentInitResponse toInitResponse(PaymentAttemptSnapshot paymentAttempt, OffsetDateTime reserveExpiresAt) {
        return new PaymentInitResponse(
            paymentAttempt.paymentAttemptId(),
            paymentAttempt.orderId(),
            paymentAttempt.provider(),
            paymentAttempt.status(),
            buildCheckoutUrl(paymentAttempt.orderId(), paymentAttempt.idempotencyKey()),
            reserveExpiresAt
        );
    }

    private String buildCheckoutUrl(Long orderId, String idempotencyKey) {
        return checkoutBaseUrl
            + "?orderId="
            + orderId
            + "&conversationId="
            + URLEncoder.encode(idempotencyKey, StandardCharsets.UTF_8);
    }

    private void recordInitMetric(String outcome) {
        meterRegistry.counter("foodrescue.payments.init.requests", "outcome", outcome).increment();
    }

    private void recordCallbackMetric(IyzicoCallbackStatus status, boolean processed, String outcome) {
        meterRegistry.counter(
            "foodrescue.payments.callback.events",
            "status", status.name().toLowerCase(Locale.ROOT),
            "processed", Boolean.toString(processed),
            "outcome", outcome
        ).increment();
    }
}
