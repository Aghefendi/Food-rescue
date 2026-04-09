package com.foodrescue.app.shared.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.controller.AdminOrderController;
import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.AdminRefundOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.audit.AuditLogService;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminOrderController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class AdminOrderRoleGuardFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderLifecycleService orderLifecycleService;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void shouldRejectRefundEndpointWhenRoleClaimMissing() throws Exception {
        mockMvc.perform(post("/v1/admin/orders/81/refund")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "reason": "CUSTOMER_REQUEST"
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectRefundEndpointWhenRoleClaimIsMerchant() throws Exception {
        mockMvc.perform(post("/v1/admin/orders/81/refund")
                .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("MERCHANT"))))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "reason": "CUSTOMER_REQUEST"
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowRefundEndpointWhenRoleClaimIsAdmin() throws Exception {
        when(orderLifecycleService.refund(eq(81L), any())).thenReturn(new AdminRefundOrderResponse(
            81L,
            OrderStatus.PAID_RESERVED,
            OrderStatus.REFUNDED,
            "REFUNDED",
            "CUSTOMER_REQUEST",
            OffsetDateTime.parse("2026-04-08T12:00:00Z")
        ));

        mockMvc.perform(post("/v1/admin/orders/81/refund")
            .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("ADMIN"))))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "reason": "CUSTOMER_REQUEST"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REFUNDED"));
    }
}
