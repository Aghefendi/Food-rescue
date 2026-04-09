package com.foodrescue.app.shared.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.bags.controller.MerchantBatchController;
import com.foodrescue.app.bags.service.MerchantBatchService;
import com.foodrescue.app.consents.controller.ConsentController;
import com.foodrescue.app.consents.service.ConsentService;
import com.foodrescue.app.notifications.controller.DeviceController;
import com.foodrescue.app.notifications.controller.FavoriteStoreController;
import com.foodrescue.app.notifications.controller.NotificationPreferencesController;
import com.foodrescue.app.notifications.service.DeviceTokenService;
import com.foodrescue.app.notifications.service.FavoriteStoreService;
import com.foodrescue.app.notifications.service.NotificationPreferencesService;
import com.foodrescue.app.orders.controller.AdminOrderController;
import com.foodrescue.app.orders.controller.MerchantOrderController;
import com.foodrescue.app.orders.controller.OrderController;
import com.foodrescue.app.orders.controller.OrderLifecycleController;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.payments.controller.AdminPaymentWebhookController;
import com.foodrescue.app.payments.controller.IyzicoPaymentController;
import com.foodrescue.app.payments.service.AdminPaymentWebhookService;
import com.foodrescue.app.payments.service.IyzicoPaymentService;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.config.SecurityConfig;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.stores.controller.AdminStoreController;
import com.foodrescue.app.stores.controller.MerchantStoreController;
import com.foodrescue.app.stores.service.AdminStoreService;
import com.foodrescue.app.stores.service.MerchantStoreService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({
    OrderController.class,
    OrderLifecycleController.class,
    MerchantOrderController.class,
    AdminOrderController.class,
    MerchantStoreController.class,
    AdminStoreController.class,
    MerchantBatchController.class,
    IyzicoPaymentController.class,
    AdminPaymentWebhookController.class,
    DeviceController.class,
    FavoriteStoreController.class,
    NotificationPreferencesController.class,
    ConsentController.class
})
@AutoConfigureMockMvc(addFilters = true)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, RoleGuardFilter.class, RateLimitFilter.class})
@TestPropertySource(properties = {
    "security.rate-limit.enabled=false",
    "security.auth.jwt-secret=test-jwt-secret-test-jwt-secret-test-jwt-secret-test-jwt-secret!"
})
@DisplayName("Authorization Matrix — all endpoints with filters enabled")
class AuthorizationMatrixTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private OrderReserveService orderReserveService;
    @MockBean private OrderLifecycleService orderLifecycleService;
    @MockBean private MerchantStoreService merchantStoreService;
    @MockBean private MerchantAccessService merchantAccessService;
    @MockBean private AdminStoreService adminStoreService;
    @MockBean private MerchantBatchService merchantBatchService;
    @MockBean private IyzicoPaymentService iyzicoPaymentService;
    @MockBean private AdminPaymentWebhookService adminPaymentWebhookService;
    @MockBean private DeviceTokenService deviceTokenService;
    @MockBean private FavoriteStoreService favoriteStoreService;
    @MockBean private NotificationPreferencesService notificationPreferencesService;
    @MockBean private ConsentService consentService;
    @MockBean private AuditLogService auditLogService;

    // ── No-token tests: RoleGuardFilter sees empty roles → 403 Forbidden ──

    @Nested
    @DisplayName("No Bearer token → 403 (RoleGuard rejects missing role claim)")
    class NoTokenTests {

        @Test void customerReserve() throws Exception {
            mockMvc.perform(post("/v1/orders/reserve")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"batchId": 1, "customerUserId": 1}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void customerActiveOrders() throws Exception {
            mockMvc.perform(get("/v1/orders/active"))
                .andExpect(status().isForbidden());
        }

        @Test void customerCancel() throws Exception {
            mockMvc.perform(post("/v1/orders/1/cancel"))
                .andExpect(status().isForbidden());
        }

        @Test void merchantOrders() throws Exception {
            mockMvc.perform(get("/v1/merchant/orders").param("storeId", "1"))
                .andExpect(status().isForbidden());
        }

        @Test void adminRefund() throws Exception {
            mockMvc.perform(post("/v1/admin/orders/1/refund")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"reason": "test"}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void merchantStoreOnboard() throws Exception {
            // Onboarding is open to any authenticated user, so without a token
            // we expect 401 (Unauthorized) instead of 403 (Forbidden).
            mockMvc.perform(post("/v1/merchant/stores/onboard")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isUnauthorized());
        }

        @Test void adminStorePending() throws Exception {
            mockMvc.perform(get("/v1/admin/stores/pending-applications"))
                .andExpect(status().isForbidden());
        }

        @Test void merchantBatchCreate() throws Exception {
            mockMvc.perform(post("/v1/merchant/batches")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isForbidden());
        }

        @Test void customerPaymentInit() throws Exception {
            mockMvc.perform(post("/v1/payments/iyzico/init")
                    .header("Idempotency-Key", "key-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"orderId": 1, "customerUserId": 1}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void customerFavoriteAdd() throws Exception {
            mockMvc.perform(post("/v1/favorites/1"))
                .andExpect(status().isForbidden());
        }

        @Test void customerDeviceRegister() throws Exception {
            mockMvc.perform(post("/v1/devices")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"userId": 1, "token": "t", "platform": "android"}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void customerConsent() throws Exception {
            mockMvc.perform(post("/v1/consents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isForbidden());
        }
    }

    // ── Wrong-role tests: endpoints should reject tokens with insufficient roles ──

    @Nested
    @DisplayName("Wrong role → 403 Forbidden")
    class WrongRoleTests {

        @Test void customerCannotAccessAdminRefund() throws Exception {
            mockMvc.perform(post("/v1/admin/orders/1/refund")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("CUSTOMER"))))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"reason": "test"}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void merchantCannotAccessAdminRefund() throws Exception {
            mockMvc.perform(post("/v1/admin/orders/1/refund")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT"))))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"reason": "test"}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void customerCannotAccessAdminStores() throws Exception {
            mockMvc.perform(get("/v1/admin/stores/pending-applications")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("CUSTOMER")))))
                .andExpect(status().isForbidden());
        }

        @Test void customerCannotAccessMerchantOrders() throws Exception {
            mockMvc.perform(get("/v1/merchant/orders")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("CUSTOMER"))))
                    .param("storeId", "1"))
                .andExpect(status().isForbidden());
        }

        @Test void customerCannotAccessMerchantBatches() throws Exception {
            mockMvc.perform(get("/v1/merchant/batches")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("CUSTOMER"))))
                    .param("storeId", "1"))
                .andExpect(status().isForbidden());
        }

        @Test void merchantCannotAccessCustomerReserve() throws Exception {
            mockMvc.perform(post("/v1/orders/reserve")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT"))))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"batchId": 1, "customerUserId": 1}
                        """)
                    .header("Idempotency-Key", "idem-1"))
                .andExpect(status().isForbidden());
        }

        @Test void merchantCannotAccessCustomerFavorites() throws Exception {
            mockMvc.perform(post("/v1/favorites/1")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT")))))
                .andExpect(status().isForbidden());
        }

        @Test void merchantCannotAccessCustomerPaymentInit() throws Exception {
            mockMvc.perform(post("/v1/payments/iyzico/init")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT"))))
                    .header("Idempotency-Key", "key-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"orderId": 1, "customerUserId": 1}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test void merchantCannotAccessAdminAuditLogs() throws Exception {
            mockMvc.perform(get("/v1/admin/audit-logs")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT")))))
                .andExpect(status().isForbidden());
        }
    }

    // ── Admin escalation: ADMIN can access merchant routes ──

    @Nested
    @DisplayName("Admin escalation — ADMIN can access /v1/merchant/* routes")
    class AdminEscalationTests {

        @Test void adminCanAccessMerchantOrders() throws Exception {
            mockMvc.perform(get("/v1/merchant/orders")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("ADMIN")).claim("user_id", 1L)))
                    .param("storeId", "1"))
                .andExpect(status().isOk());
        }

        @Test void adminCanAccessMerchantBatches() throws Exception {
            mockMvc.perform(get("/v1/merchant/batches")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("ADMIN")).claim("user_id", 1L)))
                    .param("storeId", "1"))
                .andExpect(status().isOk());
        }
    }

    // ── Consent special case: both CUSTOMER and ADMIN allowed ──

    @Nested
    @DisplayName("Consent — CUSTOMER or ADMIN, not MERCHANT")
    class ConsentRoleTests {

        @Test void merchantCannotAccessConsent() throws Exception {
            mockMvc.perform(get("/v1/consents")
                    .with(jwt().jwt(j -> j.claim("roles", List.of("MERCHANT")))))
                .andExpect(status().isForbidden());
        }
    }
}
