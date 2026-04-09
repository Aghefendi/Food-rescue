package com.foodrescue.app.orders.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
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

@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderReserveService orderReserveService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = new Jwt("mock-token", Instant.now(), Instant.now().plusSeconds(3600),
            Map.of("alg", "HS256"),
            Map.of("user_id", 404L, "sub", "404"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReserveOrder() throws Exception {
        when(orderReserveService.reserve(any())).thenReturn(new ReserveOrderResponse(
            77L,
            11L,
            404L,
            OrderStatus.PAYMENT_PENDING,
            BigDecimal.valueOf(99.90),
            "TRY",
            OffsetDateTime.parse("2026-04-06T12:00:00Z")
        ));

        mockMvc.perform(post("/v1/orders/reserve")
                .header("Idempotency-Key", "idem-web-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderId").value(77))
            .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"));
    }

    @Test
    void shouldReturnBadRequestWhenIdempotencyKeyMissing() throws Exception {
        mockMvc.perform(post("/v1/orders/reserve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void shouldReturnConflictWhenStockUnavailable() throws Exception {
        when(orderReserveService.reserve(any())).thenThrow(new ConflictException("Batch is not available for reserve"));

        mockMvc.perform(post("/v1/orders/reserve")
                .header("Idempotency-Key", "idem-web-2")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "batchId": 11,
                      "customerUserId": 404
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Operation conflict"));
    }
}
