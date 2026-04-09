package com.foodrescue.app.shared.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=true",
    "security.rate-limit.store=caffeine",
    "security.rate-limit.max-requests=1",
    "security.rate-limit.window-ms=60000",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class RateLimitFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderReserveService orderReserveService;

    @Test
    void shouldLimitSecondReserveRequestWithinWindow() throws Exception {
        when(orderReserveService.reserve(any())).thenReturn(new ReserveOrderResponse(
            77L,
            11L,
            404L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(99.90),
            "TRY",
            OffsetDateTime.parse("2026-04-08T12:00:00Z")
        ));

        mockMvc.perform(post("/v1/orders/reserve")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("CUSTOMER"))
                    .claim("user_id", 404L)))
                .header("Idempotency-Key", "idem-rate-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isOk());

        mockMvc.perform(post("/v1/orders/reserve")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("CUSTOMER"))
                    .claim("user_id", 404L)))
                .header("Idempotency-Key", "idem-rate-2")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isTooManyRequests());
    }
}
