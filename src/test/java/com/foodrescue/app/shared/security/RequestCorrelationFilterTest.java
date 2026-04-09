package com.foodrescue.app.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.controller.OrderController;
import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.shared.config.SecurityConfig;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({
    GlobalExceptionHandler.class,
    SecurityConfig.class,
    RoleGuardFilter.class,
    RateLimitFilter.class,
    RequestCorrelationFilter.class
})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class RequestCorrelationFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderReserveService orderReserveService;

    @Test
    void shouldGenerateRequestAndCorrelationIdsWhenMissing() throws Exception {
        when(orderReserveService.reserve(any())).thenReturn(new ReserveOrderResponse(
            77L,
            11L,
            404L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(99.90),
            "TRY",
            OffsetDateTime.parse("2026-04-08T12:00:00Z")
        ));

        MvcResult result = mockMvc.perform(post("/v1/orders/reserve")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("CUSTOMER"))
                    .claim("user_id", 404L)))
                .header("Idempotency-Key", "idem-correlation-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(header().exists(RequestCorrelationFilter.REQUEST_ID_HEADER))
            .andExpect(header().exists(RequestCorrelationFilter.CORRELATION_ID_HEADER))
            .andReturn();

        String requestId = result.getResponse().getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER);
        String correlationId = result.getResponse().getHeader(RequestCorrelationFilter.CORRELATION_ID_HEADER);

        assertThat(requestId).isNotBlank();
        assertThat(correlationId).isEqualTo(requestId);
    }

    @Test
    void shouldPreserveIncomingRequestAndCorrelationIds() throws Exception {
        when(orderReserveService.reserve(any())).thenReturn(new ReserveOrderResponse(
            88L,
            12L,
            404L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(109.90),
            "TRY",
            OffsetDateTime.parse("2026-04-08T13:00:00Z")
        ));

        mockMvc.perform(post("/v1/orders/reserve")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("CUSTOMER"))
                    .claim("user_id", 404L)))
                .header("Idempotency-Key", "idem-correlation-2")
                .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-123")
                .header(RequestCorrelationFilter.CORRELATION_ID_HEADER, "corr-xyz")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 12,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(header().string(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-123"))
            .andExpect(header().string(RequestCorrelationFilter.CORRELATION_ID_HEADER, "corr-xyz"));
    }
}