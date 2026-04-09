package com.foodrescue.app.orders.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.MerchantDailySalesSummaryResponse;
import com.foodrescue.app.orders.dto.MerchantOrderResponse;
import com.foodrescue.app.orders.dto.RedeemOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.security.MerchantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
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

@WebMvcTest(MerchantOrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class MerchantOrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderLifecycleService orderLifecycleService;

    @MockBean
    private MerchantAccessService merchantAccessService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
            .header("alg", "HS256")
            .claim("user_id", 1L)
            .claim("roles", List.of("MERCHANT"))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void shouldListMerchantOrders() throws Exception {
        when(orderLifecycleService.getMerchantOrders(3001L)).thenReturn(List.of(new MerchantOrderResponse(
            81L,
            901L,
            3001L,
            5001L,
            OrderStatus.PAID_RESERVED,
            BigDecimal.valueOf(89.90),
            "TRY",
            OffsetDateTime.parse("2026-04-07T17:00:00Z"),
            OffsetDateTime.parse("2026-04-07T19:00:00Z"),
            OffsetDateTime.parse("2026-04-07T15:00:00Z"),
            null
        )));

        mockMvc.perform(get("/v1/merchant/orders").queryParam("storeId", "3001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].orderId").value(81))
            .andExpect(jsonPath("$[0].status").value("PAID_RESERVED"));
    }

    @Test
    void shouldRedeemOrder() throws Exception {
        when(orderLifecycleService.redeem(any(), any())).thenReturn(new RedeemOrderResponse(
            81L,
            3001L,
            OrderStatus.REDEEMED,
            OffsetDateTime.parse("2026-04-07T18:10:00Z")
        ));

        mockMvc.perform(post("/v1/merchant/orders/81/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "storeId": 3001,
                      "pickupCode": "123456"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REDEEMED"));
    }

    @Test
    void shouldRejectRedeemWhenStoreIdMissing() throws Exception {
        mockMvc.perform(post("/v1/merchant/orders/81/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pickupCode": "123456"
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void shouldReturnDailySalesSummary() throws Exception {
        when(orderLifecycleService.getDailySalesSummary(
            3001L,
            LocalDate.parse("2026-04-01"),
            LocalDate.parse("2026-04-07")
        )).thenReturn(List.of(new MerchantDailySalesSummaryResponse(
            LocalDate.parse("2026-04-07"),
            10,
            7,
            2,
            1,
            BigDecimal.valueOf(699.30),
            BigDecimal.valueOf(89.90),
            BigDecimal.valueOf(609.40)
        )));

        mockMvc.perform(get("/v1/merchant/orders/summary")
                .queryParam("storeId", "3001")
                .queryParam("fromDate", "2026-04-01")
                .queryParam("toDate", "2026-04-07"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].summaryDate").value("2026-04-07"))
            .andExpect(jsonPath("$[0].netRevenue").value(609.40));
    }
}
