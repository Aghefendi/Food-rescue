package com.foodrescue.app.shared.security;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.payments.controller.AdminPaymentWebhookController;
import com.foodrescue.app.payments.service.AdminPaymentWebhookService;
import com.foodrescue.app.shared.config.SecurityConfig;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminPaymentWebhookController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class AdminPaymentWebhookRoleGuardFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminPaymentWebhookService adminPaymentWebhookService;

    @Test
    void shouldRejectWebhookLogsWhenRoleClaimMissing() throws Exception {
        mockMvc.perform(get("/v1/admin/payments/webhooks"))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectWebhookLogsWhenRoleClaimIsMerchant() throws Exception {
        mockMvc.perform(get("/v1/admin/payments/webhooks")
                .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("MERCHANT")))))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowWebhookLogsWhenRoleClaimIsAdmin() throws Exception {
        when(adminPaymentWebhookService.latest(anyInt())).thenReturn(List.of());

        mockMvc.perform(get("/v1/admin/payments/webhooks")
                .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("ADMIN")))))
            .andExpect(status().isOk());
    }
}
