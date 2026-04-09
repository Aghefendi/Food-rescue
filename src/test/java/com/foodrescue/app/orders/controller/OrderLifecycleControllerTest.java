package com.foodrescue.app.orders.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ActiveOrderResponse;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.dto.OrderHistoryResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderLifecycleController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class OrderLifecycleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderLifecycleService orderLifecycleService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = new Jwt("mock-token", Instant.now(), Instant.now().plusSeconds(3600),
            Map.of("alg", "HS256"),
            Map.of("user_id", 51L, "sub", "51"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnActiveOrders() throws Exception {
        when(orderLifecycleService.getActiveOrders(51L)).thenReturn(List.of(new ActiveOrderResponse(
            81L,
            901L,
            3001L,
            OrderStatus.PAID_RESERVED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.parse("2026-04-07T17:00:00Z"),
            OffsetDateTime.parse("2026-04-07T19:00:00Z"),
            OffsetDateTime.parse("2026-04-07T19:30:00Z"),
            "123456",
            "qr-token"
        )));

        mockMvc.perform(get("/v1/orders/active").queryParam("customerUserId", "51"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].orderId").value(81))
            .andExpect(jsonPath("$[0].pickupQrToken").value("qr-token"));
    }

    @Test
    void shouldReturnHistoryOrders() throws Exception {
        when(orderLifecycleService.getOrderHistory(51L)).thenReturn(List.of(new OrderHistoryResponse(
            81L,
            901L,
            3001L,
            OrderStatus.REDEEMED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.parse("2026-04-07T15:00:00Z"),
            OffsetDateTime.parse("2026-04-07T18:00:00Z"),
            null
        )));

        mockMvc.perform(get("/v1/orders/history").queryParam("customerUserId", "51"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("REDEEMED"));
    }

    @Test
    void shouldRejectActiveOrdersWhenCustomerIdMissing() throws Exception {
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/v1/orders/active"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldCancelOrder() throws Exception {
        when(orderLifecycleService.cancelOrder(81L, 51L)).thenReturn(new CancelOrderResponse(
            81L,
            OrderStatus.PAID_RESERVED,
            OrderStatus.CANCELLED,
            OffsetDateTime.parse("2026-04-07T12:10:00Z")
        ));

        mockMvc.perform(post("/v1/orders/81/cancel").queryParam("customerUserId", "51"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderId").value(81))
            .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
