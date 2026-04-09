package com.foodrescue.app.shared.security;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.config.SecurityConfig;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.service.AdminStoreService;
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

@WebMvcTest(com.foodrescue.app.stores.controller.AdminStoreController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
class RoleGuardFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminStoreService adminStoreService;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void shouldRejectAdminEndpointWhenRoleClaimMissing() throws Exception {
        mockMvc.perform(post("/v1/admin/stores/5/approve"))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectAdminEndpointWhenRoleClaimIsMerchant() throws Exception {
        mockMvc.perform(post("/v1/admin/stores/5/approve")
                .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("MERCHANT")))))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminEndpointWhenRoleClaimIsAdmin() throws Exception {
        when(adminStoreService.approveStore(anyLong())).thenReturn(new AdminApproveStoreResponse(
            5L,
            StoreStatus.ACTIVE,
            OffsetDateTime.parse("2026-04-08T09:00:00Z")
        ));

        mockMvc.perform(post("/v1/admin/stores/5/approve")
        .with(jwt().jwt(jwt -> jwt.claim("roles", List.of("ADMIN")))))
            .andExpect(status().isOk());
    }
}
