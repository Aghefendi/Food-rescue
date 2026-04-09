package com.foodrescue.app.payments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import com.foodrescue.app.payments.dto.PaymentWebhookRecordResponse;
import com.foodrescue.app.payments.repository.PaymentRepository;
import com.foodrescue.app.payments.repository.PaymentWebhookRecordSnapshot;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminPaymentWebhookServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    private AdminPaymentWebhookService adminPaymentWebhookService;

    @BeforeEach
    void setUp() {
        adminPaymentWebhookService = new AdminPaymentWebhookService(paymentRepository);
    }

    @Test
    void shouldReturnLatestWebhookRecords() {
        when(paymentRepository.findLatestWebhookRecords(100)).thenReturn(List.of(new PaymentWebhookRecordSnapshot(
            420L,
            77L,
            "IYZICO",
            "iyzi-ref-1",
            "pay-1",
            PaymentAttemptStatus.SUCCESS,
            "{\"status\":\"SUCCESS\"}",
            OffsetDateTime.parse("2026-04-06T12:00:00Z"),
            OffsetDateTime.parse("2026-04-06T12:01:00Z")
        )));

        List<PaymentWebhookRecordResponse> response = adminPaymentWebhookService.latest(100);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).callbackReceived()).isTrue();
        assertThat(response.get(0).paymentStatus()).isEqualTo(PaymentAttemptStatus.SUCCESS);
    }

    @Test
    void shouldClampLimitWithinBounds() {
        when(paymentRepository.findLatestWebhookRecords(200)).thenReturn(List.of());

        List<PaymentWebhookRecordResponse> response = adminPaymentWebhookService.latest(500);

        assertThat(response).isEmpty();
    }
}
