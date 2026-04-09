package com.foodrescue.app.shared.security;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.controller.OrderLifecycleController;
import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.config.SecurityConfig;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderLifecycleController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class OrderLifecycleRoleGuardFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderLifecycleService orderLifecycleService;

    @Test
    void shouldRejectCancelWhenRoleClaimMissing() throws Exception {
        mockMvc.perform(post("/v1/orders/81/cancel"))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectCancelWhenRoleClaimIsMerchant() throws Exception {
        mockMvc.perform(post("/v1/orders/81/cancel")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("MERCHANT"))
                    .claim("user_id", 501L))))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowCancelWhenRoleClaimIsCustomer() throws Exception {
        when(orderLifecycleService.cancelOrder(anyLong(), anyLong())).thenReturn(new CancelOrderResponse(
            81L,
            OrderStatus.PAID_RESERVED,
            OrderStatus.CANCELLED,
            OffsetDateTime.parse("2026-04-07T12:10:00Z")
        ));

        mockMvc.perform(post("/v1/orders/81/cancel")
                .with(jwt().jwt(jwt -> jwt
                    .claim("roles", List.of("CUSTOMER"))
                    .claim("user_id", 501L))))
            .andExpect(status().isOk());
    }
}
