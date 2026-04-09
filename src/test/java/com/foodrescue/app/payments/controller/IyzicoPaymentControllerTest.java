package com.foodrescue.app.payments.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import com.foodrescue.app.payments.dto.IyzicoCallbackResponse;
import com.foodrescue.app.payments.dto.PaymentInitResponse;
import com.foodrescue.app.payments.service.IyzicoPaymentService;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(IyzicoPaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class IyzicoPaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IyzicoPaymentService iyzicoPaymentService;

    @MockBean
    private AuditLogService auditLogService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = new Jwt("mock-token", Instant.now(), Instant.now().plusSeconds(3600),
            Map.of("alg", "HS256"),
            Map.of("user_id", 501L, "sub", "501"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldInitPayment() throws Exception {
        when(iyzicoPaymentService.initPayment(any())).thenReturn(new PaymentInitResponse(
            420L,
            77L,
            "IYZICO",
            PaymentAttemptStatus.INITIATED,
            "https://sandbox.iyzico.local/checkout?orderId=77&conversationId=pay-1",
            OffsetDateTime.parse("2026-04-06T12:00:00Z")
        ));

        mockMvc.perform(post("/v1/payments/iyzico/init")
                .header("Idempotency-Key", "pay-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "customerUserId": 501
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paymentAttemptId").value(420))
            .andExpect(jsonPath("$.paymentStatus").value("INITIATED"));
    }

    @Test
    void shouldRejectInitWhenIdempotencyHeaderMissing() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/init")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "customerUserId": 501
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void shouldProcessCallback() throws Exception {
        when(iyzicoPaymentService.processCallback(any())).thenReturn(new IyzicoCallbackResponse(
            77L,
            OrderStatus.PAID_RESERVED,
            PaymentAttemptStatus.SUCCESS,
            true
        ));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{\\"status\\":\\"SUCCESS\\"}"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed").value(true))
            .andExpect(jsonPath("$.orderStatus").value("PAID_RESERVED"));
    }

    @Test
    void shouldRejectCallbackWhenSignatureIsInvalid() throws Exception {
        when(iyzicoPaymentService.processCallback(any()))
            .thenThrow(new UnauthorizedException("Invalid iyzico callback signature"));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "invalid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    // --- New test cases ---

    @Test
    void shouldRejectCallbackWhenSignatureHeaderMissing() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectCallbackWithMalformedJson() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ invalid json !!!"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void shouldRejectCallbackWithMissingRequiredFields() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": null,
                      "idempotencyKey": "",
                      "providerReference": "",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInitWithMalformedJson() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/init")
                .header("Idempotency-Key", "pay-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("not a json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void shouldRejectInitWithNegativeOrderId() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/init")
                .header("Idempotency-Key", "pay-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": -1,
                      "customerUserId": 501
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInitWithBlankIdempotencyKey() throws Exception {
        mockMvc.perform(post("/v1/payments/iyzico/init")
                .header("Idempotency-Key", "   ")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "customerUserId": 501
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnConflictWhenServiceThrowsConflict() throws Exception {
        when(iyzicoPaymentService.processCallback(any()))
            .thenThrow(new ConflictException("Payment already processed"));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Operation conflict"));
    }

    @Test
    void shouldReturnNotFoundWhenServiceThrowsNotFound() throws Exception {
        when(iyzicoPaymentService.processCallback(any()))
            .thenThrow(new ResourceNotFoundException("Order not found"));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Resource not found"));
    }

    @Test
    void shouldHandleFailedCallbackStatus() throws Exception {
        when(iyzicoPaymentService.processCallback(any())).thenReturn(new IyzicoCallbackResponse(
            77L,
            OrderStatus.CANCELLED,
            PaymentAttemptStatus.FAILED,
            true
        ));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "FAILED",
                      "rawPayload": "{\\"status\\":\\"FAILED\\"}"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed").value(true))
            .andExpect(jsonPath("$.paymentStatus").value("FAILED"))
            .andExpect(jsonPath("$.orderStatus").value("CANCELLED"));
    }

    @Test
    void shouldVerifyAuditLogCalledOnCallback() throws Exception {
        when(iyzicoPaymentService.processCallback(any())).thenReturn(new IyzicoCallbackResponse(
            77L,
            OrderStatus.PAID_RESERVED,
            PaymentAttemptStatus.SUCCESS,
            true
        ));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{\\"status\\":\\"SUCCESS\\"}"
                    }
                    """))
            .andExpect(status().isOk());

        verify(auditLogService).log(
            isNull(),
            eq("PAYMENT_CALLBACK_SUCCESS"),
            eq("ORDER"),
            eq("77"),
            anyString(),
            anyString()
        );
    }

    @Test
    void shouldVerifyAuditLogCalledOnFailedCallback() throws Exception {
        when(iyzicoPaymentService.processCallback(any()))
            .thenThrow(new ResourceNotFoundException("Order not found"));

        mockMvc.perform(post("/v1/payments/iyzico/callback")
                .header("X-Iyzico-Signature", "valid-signature")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "orderId": 77,
                      "idempotencyKey": "pay-1",
                      "providerReference": "iyzi-ref-1",
                      "status": "SUCCESS",
                      "rawPayload": "{}"
                    }
                    """))
            .andExpect(status().isNotFound());

        verify(auditLogService).log(
            isNull(),
            eq("PAYMENT_CALLBACK_FAILED"),
            eq("ORDER"),
            eq("77"),
            anyString(),
            anyString()
        );
    }
}
