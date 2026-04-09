package com.foodrescue.app.payments.service;

import com.foodrescue.app.payments.dto.PaymentWebhookRecordResponse;
import com.foodrescue.app.payments.repository.PaymentRepository;
import com.foodrescue.app.payments.repository.PaymentWebhookRecordSnapshot;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminPaymentWebhookService {

    private final PaymentRepository paymentRepository;

    public AdminPaymentWebhookService(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional(readOnly = true)
    public List<PaymentWebhookRecordResponse> latest(int requestedLimit) {
        int limit = Math.max(1, Math.min(requestedLimit, 200));
        return paymentRepository.findLatestWebhookRecords(limit).stream()
            .map(this::toResponse)
            .toList();
    }

    private PaymentWebhookRecordResponse toResponse(PaymentWebhookRecordSnapshot snapshot) {
        return new PaymentWebhookRecordResponse(
            snapshot.paymentAttemptId(),
            snapshot.orderId(),
            snapshot.provider(),
            snapshot.providerReference(),
            snapshot.idempotencyKey(),
            snapshot.status(),
            snapshot.rawCallbackPayload() != null && !snapshot.rawCallbackPayload().isBlank(),
            snapshot.createdAt(),
            snapshot.finalizedAt()
        );
    }
}
