package com.foodrescue.app.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.app.AbstractIntegrationIT;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class ApiEndpointIntegrationIT extends AbstractIntegrationIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String customerToken;
    private String merchantToken;
    private String adminToken;
    private long customerId;
    private long merchantId;
    private long adminId;
    @BeforeEach
    void setUpUsers() throws Exception {
        // Create users via mock auth flow
        customerToken = loginAndGetToken("+100551111111", "CUSTOMER");
        merchantToken = loginAndGetToken("+100552222222", "MERCHANT");
        adminToken = loginAndGetToken("+100553333333", "ADMIN");

        customerId = getUserIdFromToken(customerToken);
        merchantId = getUserIdFromToken(merchantToken);
        adminId = getUserIdFromToken(adminToken);
    }

    // ═══════════════════════════════════════════
    // AUTH TESTS
    // ═══════════════════════════════════════════

    @Nested
    class AuthTests {

        @Test
        void loginAndVerify_shouldReturnJwt() throws Exception {
            // Login
            MvcResult loginResult = mockMvc.perform(post("/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"phoneE164": "+100559999999", "roles": ["CUSTOMER"]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").isNotEmpty())
                .andExpect(jsonPath("$.otpCode").value("000000"))
                .andReturn();

            String loginId = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("loginId").asText();

            // Verify
            mockMvc.perform(post("/auth/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {"loginId": "%s", "otpCode": "000000"}
                        """, loginId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(3600));
        }

        @Test
        void verify_withWrongOtp_shouldReturn401() throws Exception {
            MvcResult loginResult = mockMvc.perform(post("/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"phoneE164": "+100558888888", "roles": ["CUSTOMER"]}
                        """))
                .andExpect(status().isOk())
                .andReturn();

            String loginId = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("loginId").asText();

            mockMvc.perform(post("/auth/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {"loginId": "%s", "otpCode": "999999"}
                        """, loginId)))
                .andExpect(status().isUnauthorized());
        }

        @Test
        void verify_withExpiredLoginId_shouldReturn401() throws Exception {
            mockMvc.perform(post("/auth/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"loginId": "non-existent-id", "otpCode": "000000"}
                        """))
                .andExpect(status().isUnauthorized());
        }

        @Test
        void protectedEndpoint_withoutToken_shouldReturn401() throws Exception {
            mockMvc.perform(get("/v1/orders/active")
                    .param("customerUserId", "1"))
                .andExpect(status().isUnauthorized());
        }
    }

    // ═══════════════════════════════════════════
    // DISCOVERY TESTS
    // ═══════════════════════════════════════════

    @Nested
    class DiscoveryTests {

        private long storeId;

        @BeforeEach
        void setUpStore() {
            storeId = insertStoreWithLocation(
                "Test Firin", "Test Firin Display", "BAKERY", "Istanbul",
                41.0, 29.0, "ACTIVE"
            );
            insertMerchantMember(storeId, merchantId, "OWNER");
            insertPublishedBatch(storeId, merchantId,
                BigDecimal.valueOf(29.90), 10,
                OffsetDateTime.now().plusHours(1),
                OffsetDateTime.now().plusHours(4),
                OffsetDateTime.now().plusHours(3)
            );
        }

        @Test
        void nearby_noParams_shouldReturnAllBags() throws Exception {
            mockMvc.perform(get("/v1/bags/nearby")
                    .param("radiusMeters", "0")
                    .param("limit", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].storeDisplayName").value("Test Firin Display"))
                .andExpect(jsonPath("$[0].category").value("BAKERY"))
                .andExpect(jsonPath("$[0].salePrice").value(29.90))
                .andExpect(jsonPath("$[0].storeLat").value(41.0))
                .andExpect(jsonPath("$[0].storeLng").value(29.0));
        }

        @Test
        void nearby_withLocation_shouldReturnDistance() throws Exception {
            mockMvc.perform(get("/v1/bags/nearby")
                    .param("lat", "36.78")
                    .param("lng", "35.78")
                    .param("radiusMeters", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].distanceMeters").isNumber())
                .andExpect(jsonPath("$[0].distanceMeters").value(
                    org.hamcrest.Matchers.greaterThan(500000.0) // Istanbul→Adana > 500km
                ));
        }

        @Test
        void nearby_withCategoryFilter_shouldFilter() throws Exception {
            // Insert a CAFE store
            long cafeStoreId = insertStoreWithLocation(
                "Test Cafe", "Test Cafe Display", "CAFE", "Istanbul",
                41.01, 29.01, "ACTIVE"
            );
            insertMerchantMember(cafeStoreId, merchantId, "OWNER");
            insertPublishedBatch(cafeStoreId, merchantId,
                BigDecimal.valueOf(34.90), 5,
                OffsetDateTime.now().plusHours(1),
                OffsetDateTime.now().plusHours(4),
                OffsetDateTime.now().plusHours(3)
            );

            // Filter by BAKERY — should only return bakery
            MvcResult result = mockMvc.perform(get("/v1/bags/nearby")
                    .param("radiusMeters", "0")
                    .param("category", "BAKERY"))
                .andExpect(status().isOk())
                .andReturn();

            JsonNode bags = objectMapper.readTree(result.getResponse().getContentAsString());
            assertThat(bags).allMatch(b -> b.get("category").asText().equals("BAKERY"));
        }

        @Test
        void nearby_withCityFilter_shouldFilter() throws Exception {
            // Insert an Ankara store
            long ankaraStoreId = insertStoreWithLocation(
                "Ankara Firin", "Ankara Firin Display", "BAKERY", "Ankara",
                39.93, 32.86, "ACTIVE"
            );
            insertMerchantMember(ankaraStoreId, merchantId, "OWNER");
            insertPublishedBatch(ankaraStoreId, merchantId,
                BigDecimal.valueOf(19.90), 5,
                OffsetDateTime.now().plusHours(1),
                OffsetDateTime.now().plusHours(4),
                OffsetDateTime.now().plusHours(3)
            );

            MvcResult result = mockMvc.perform(get("/v1/bags/nearby")
                    .param("radiusMeters", "0")
                    .param("city", "Ankara"))
                .andExpect(status().isOk())
                .andReturn();

            JsonNode bags = objectMapper.readTree(result.getResponse().getContentAsString());
            assertThat(bags).isNotEmpty();
            assertThat(bags.get(0).get("storeDisplayName").asText()).isEqualTo("Ankara Firin Display");
        }

        @Test
        void nearby_withInvalidLat_shouldReturn400() throws Exception {
            mockMvc.perform(get("/v1/bags/nearby")
                    .param("lat", "999")
                    .param("lng", "35.0"))
                .andExpect(status().isBadRequest());
        }
    }

    // ═══════════════════════════════════════════
    // STORE TESTS
    // ═══════════════════════════════════════════

    @Nested
    class StoreTests {

        @Test
        void getStore_shouldReturnPublicInfo() throws Exception {
            long storeId = insertStoreWithLocation(
                "Public Store", "Public Store Display", "MARKET", "Istanbul",
                41.0, 29.0, "ACTIVE"
            );

            mockMvc.perform(get("/v1/stores/" + storeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Public Store Display"))
                .andExpect(jsonPath("$.category").value("MARKET"));
        }

        @Test
        void getStore_nonExistent_shouldReturn404() throws Exception {
            mockMvc.perform(get("/v1/stores/99999"))
                .andExpect(status().isNotFound());
        }
    }

    // ═══════════════════════════════════════════
    // FAVORITES TESTS
    // ═══════════════════════════════════════════

    @Nested
    class FavoriteTests {

        private long storeId;

        @BeforeEach
        void setUpStore() {
            storeId = insertStoreWithLocation(
                "Fav Store", "Fav Store Display", "CAFE", "Istanbul",
                41.0, 29.0, "ACTIVE"
            );
        }

        @Test
        void addAndListFavorites_shouldWork() throws Exception {
            // Add favorite
            mockMvc.perform(post("/v1/favorites/" + storeId)
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk());

            // List favorites
            mockMvc.perform(get("/v1/favorites")
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].storeId").value(storeId));
        }

        @Test
        void removeFavorite_shouldWork() throws Exception {
            // Add
            mockMvc.perform(post("/v1/favorites/" + storeId)
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk());

            // Remove
            mockMvc.perform(delete("/v1/favorites/" + storeId)
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk());

            // List — should be empty
            mockMvc.perform(get("/v1/favorites")
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        void addFavorite_withoutAuth_shouldReturn401() throws Exception {
            mockMvc.perform(post("/v1/favorites/" + storeId))
                .andExpect(status().isUnauthorized());
        }
    }

    // ═══════════════════════════════════════════
    // ORDER TESTS
    // ═══════════════════════════════════════════

    @Nested
    class OrderTests {

        private long storeId;
        private long batchId;

        @BeforeEach
        void setUpBatch() {
            storeId = insertStoreWithLocation(
                "Order Store", "Order Store Display", "RESTAURANT", "Istanbul",
                41.0, 29.0, "ACTIVE"
            );
            insertMerchantMember(storeId, merchantId, "OWNER");
            batchId = insertPublishedBatch(storeId, merchantId,
                BigDecimal.valueOf(59.90), 5,
                OffsetDateTime.now().plusHours(2),
                OffsetDateTime.now().plusHours(5),
                OffsetDateTime.now().plusHours(4)
            );
        }

        @Test
        void reserveOrder_shouldCreateOrder() throws Exception {
            String idempotencyKey = UUID.randomUUID().toString();

            mockMvc.perform(post("/v1/orders/reserve")
                    .header("Authorization", "Bearer " + customerToken)
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {"batchId": %d, "customerUserId": %d}
                        """, batchId, customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").isNumber())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"));
        }

        @Test
        void reserveOrder_duplicate_shouldBeIdempotent() throws Exception {
            String idempotencyKey = UUID.randomUUID().toString();
            String body = String.format("""
                {"batchId": %d, "customerUserId": %d}
                """, batchId, customerId);

            // First reserve
            MvcResult first = mockMvc.perform(post("/v1/orders/reserve")
                    .header("Authorization", "Bearer " + customerToken)
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isOk())
                .andReturn();

            // Same idempotency key
            MvcResult second = mockMvc.perform(post("/v1/orders/reserve")
                    .header("Authorization", "Bearer " + customerToken)
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isOk())
                .andReturn();

            // Should return same orderId
            long firstOrderId = objectMapper.readTree(first.getResponse().getContentAsString())
                .get("orderId").asLong();
            long secondOrderId = objectMapper.readTree(second.getResponse().getContentAsString())
                .get("orderId").asLong();
            assertThat(firstOrderId).isEqualTo(secondOrderId);
        }

        @Test
        void reserveOrder_withoutIdempotencyKey_shouldReturn400() throws Exception {
            mockMvc.perform(post("/v1/orders/reserve")
                    .header("Authorization", "Bearer " + customerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {"batchId": %d, "customerUserId": %d}
                        """, batchId, customerId)))
                .andExpect(status().isBadRequest());
        }

        @Test
        void activeOrders_shouldReturnCustomerOrders() throws Exception {
            // Reserve an order first
            mockMvc.perform(post("/v1/orders/reserve")
                    .header("Authorization", "Bearer " + customerToken)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {"batchId": %d, "customerUserId": %d}
                        """, batchId, customerId)))
                .andExpect(status().isOk());

            // Check active orders
            mockMvc.perform(get("/v1/orders/active")
                    .header("Authorization", "Bearer " + customerToken)
                    .param("customerUserId", String.valueOf(customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].status").value("PAYMENT_PENDING"));
        }
    }

    // ═══════════════════════════════════════════
    // SECURITY / ROLE GUARD TESTS
    // ═══════════════════════════════════════════

    @Nested
    class SecurityTests {

        @Test
        void customerCannotAccessMerchantEndpoints() throws Exception {
            mockMvc.perform(get("/v1/merchant/stores")
                    .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        }

        @Test
        void customerCannotAccessAdminEndpoints() throws Exception {
            mockMvc.perform(get("/v1/admin/stores/pending-applications")
                    .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        }

        @Test
        void merchantCannotAccessAdminEndpoints() throws Exception {
            mockMvc.perform(get("/v1/admin/stores/pending-applications")
                    .header("Authorization", "Bearer " + merchantToken))
                .andExpect(status().isForbidden());
        }

        @Test
        void adminCanAccessAdminEndpoints() throws Exception {
            mockMvc.perform(get("/v1/admin/stores/pending-applications")
                    .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        }
    }

    // ═══════════════════════════════════════════
    // HELPER METHODS
    // ═══════════════════════════════════════════

    private String loginAndGetToken(String phone, String role) throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {"phoneE164": "%s", "roles": ["%s"]}
                    """, phone, role)))
            .andExpect(status().isOk())
            .andReturn();

        String loginId = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .get("loginId").asText();

        MvcResult verifyResult = mockMvc.perform(post("/auth/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {"loginId": "%s", "otpCode": "000000"}
                    """, loginId)))
            .andExpect(status().isOk())
            .andReturn();

        return objectMapper.readTree(verifyResult.getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private long getUserIdFromToken(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phoneE164": "+100550000000", "roles": ["CUSTOMER"]}
                    """))
            .andReturn();
        // Extract user_id from JWT claims
        String[] parts = token.split("\\.");
        String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]));
        return objectMapper.readTree(payload).get("user_id").asLong();
    }
}
