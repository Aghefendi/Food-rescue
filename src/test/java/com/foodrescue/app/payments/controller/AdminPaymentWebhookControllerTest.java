package com.foodrescue.app.payments.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import com.foodrescue.app.payments.dto.PaymentWebhookRecordResponse;
import com.foodrescue.app.payments.service.AdminPaymentWebhookService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminPaymentWebhookController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminPaymentWebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminPaymentWebhookService adminPaymentWebhookService;

    @Test
    void shouldReturnLatestWebhookRecords() throws Exception {
        when(adminPaymentWebhookService.latest(50)).thenReturn(List.of(new PaymentWebhookRecordResponse(
            420L,
            77L,
            "IYZICO",
            "iyzi-ref-1",
            "pay-1",
            PaymentAttemptStatus.SUCCESS,
            true,
            OffsetDateTime.parse("2026-04-06T12:00:00Z"),
            OffsetDateTime.parse("2026-04-06T12:01:00Z")
        )));

        mockMvc.perform(get("/v1/admin/payments/webhooks").queryParam("limit", "50"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].paymentAttemptId").value(420))
            .andExpect(jsonPath("$[0].callbackReceived").value(true));
    }

    // --- New test cases ---

    @Test
    void shouldReturnEmptyArrayWhenNoWebhooks() throws Exception {
        when(adminPaymentWebhookService.latest(100)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/v1/admin/payments/webhooks"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void shouldDefaultLimitTo100WhenNotProvided() throws Exception {
        when(adminPaymentWebhookService.latest(100)).thenReturn(List.of(new PaymentWebhookRecordResponse(
            1L, 10L, "IYZICO", "ref-1", "key-1",
            PaymentAttemptStatus.SUCCESS, true,
            OffsetDateTime.parse("2026-04-06T12:00:00Z"),
            OffsetDateTime.parse("2026-04-06T12:01:00Z")
        )));

        mockMvc.perform(get("/v1/admin/payments/webhooks"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].paymentAttemptId").value(1));

        verify(adminPaymentWebhookService).latest(100);
    }

    @Test
    void shouldAcceptCustomLimit() throws Exception {
        when(adminPaymentWebhookService.latest(50)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/v1/admin/payments/webhooks").queryParam("limit", "50"))
            .andExpect(status().isOk());

        verify(adminPaymentWebhookService).latest(50);
    }

    @Test
    void shouldReturnWebhookFieldsCorrectly() throws Exception {
        when(adminPaymentWebhookService.latest(100)).thenReturn(List.of(new PaymentWebhookRecordResponse(
            420L,
            77L,
            "IYZICO",
            "iyzi-ref-1",
            "pay-1",
            PaymentAttemptStatus.SUCCESS,
            true,
            OffsetDateTime.parse("2026-04-06T12:00:00Z"),
            OffsetDateTime.parse("2026-04-06T12:01:00Z")
        )));

        mockMvc.perform(get("/v1/admin/payments/webhooks"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].paymentAttemptId").value(420))
            .andExpect(jsonPath("$[0].orderId").value(77))
            .andExpect(jsonPath("$[0].provider").value("IYZICO"))
            .andExpect(jsonPath("$[0].providerReference").value("iyzi-ref-1"))
            .andExpect(jsonPath("$[0].idempotencyKey").value("pay-1"))
            .andExpect(jsonPath("$[0].paymentStatus").value("SUCCESS"))
            .andExpect(jsonPath("$[0].callbackReceived").value(true))
            .andExpect(jsonPath("$[0].createdAt").value("2026-04-06T12:00:00Z"))
            .andExpect(jsonPath("$[0].finalizedAt").value("2026-04-06T12:01:00Z"));
    }
}
