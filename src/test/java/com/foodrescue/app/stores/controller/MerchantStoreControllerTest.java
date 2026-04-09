package com.foodrescue.app.stores.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.security.MerchantAccessService;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.MerchantOnboardingResponse;
import com.foodrescue.app.stores.dto.PickupSlotResponse;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.service.MerchantStoreService;
import java.time.DayOfWeek;
import java.time.Instant;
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

@WebMvcTest(MerchantStoreController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class MerchantStoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MerchantStoreService merchantStoreService;

    @MockBean
    private MerchantAccessService merchantAccessService;

    @MockBean
    private AuditLogService auditLogService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
            .header("alg", "HS256")
            .claim("user_id", 17L)
            .claim("roles", List.of("MERCHANT"))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void shouldOnboardMerchantStore() throws Exception {
        when(merchantStoreService.onboard(any())).thenReturn(new MerchantOnboardingResponse(
            18L,
            StoreStatus.PENDING_APPROVAL,
            "Store onboarding created"
        ));

        mockMvc.perform(post("/v1/merchant/stores/onboard")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "merchantUserId": 17,
                      "legalName": "Beyaz Firin Ltd.",
                      "displayName": "Beyaz Firin",
                      "category": "BAKERY",
                      "phone": "+100551112233",
                      "addressLine": "Cemalpasa Mah. 1",
                      "district": "Seyhan",
                      "city": "Adana",
                      "pickupPolicyText": "Pickup 18:00-21:00",
                      "pickupSlots": [
                        {"dayOfWeek": "MONDAY", "startTime": "18:00", "endTime": "21:00"}
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeId").value(18))
            .andExpect(jsonPath("$.merchantStatus").value("PENDING_APPROVAL"));
    }

    @Test
    void shouldReturnBadRequestForInvalidOnboardingPayload() throws Exception {
        mockMvc.perform(post("/v1/merchant/stores/onboard")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "merchantUserId": 0,
                      "legalName": "",
                      "displayName": "",
                      "category": "",
                      "phone": "",
                      "addressLine": "",
                      "district": "",
                      "city": "",
                      "pickupPolicyText": ""
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void shouldReturnConflictForOverlappingSlots() throws Exception {
        when(merchantStoreService.replacePickupSlots(any(), any()))
            .thenThrow(new ConflictException("Overlapping pickup slot detected for FRIDAY"));

        mockMvc.perform(put("/v1/merchant/stores/3/pickup-slots")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "slots": [
                        {"dayOfWeek": "FRIDAY", "startTime": "18:00", "endTime": "20:00"},
                        {"dayOfWeek": "FRIDAY", "startTime": "19:30", "endTime": "21:00"}
                      ]
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Operation conflict"));
    }

    @Test
    void shouldReplacePickupSlots() throws Exception {
        when(merchantStoreService.replacePickupSlots(any(), any())).thenReturn(List.of(
            new PickupSlotResponse(1L, DayOfWeek.MONDAY, "18:00", "21:00")
        ));

        mockMvc.perform(put("/v1/merchant/stores/4/pickup-slots")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "slots": [
                        {"dayOfWeek": "MONDAY", "startTime": "18:00", "endTime": "21:00"}
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].dayOfWeek").value("MONDAY"));
    }

    @Test
    void shouldUpdateStoreProfile() throws Exception {
        when(merchantStoreService.updateStore(eq(3L), any())).thenReturn(new StoreDetailResponse(
            3L, "Updated Store", "BAKERY", "+100559998877",
            "New Address", "Seyhan", "Adana", StoreStatus.ACTIVE, "New policy"
        ));

        mockMvc.perform(patch("/v1/merchant/stores/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "phone": "+100559998877",
                      "addressLine": "New Address",
                      "district": "Seyhan",
                      "city": "Adana",
                      "pickupPolicyText": "New policy"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(3))
            .andExpect(jsonPath("$.phone").value("+100559998877"));
    }

    @Test
    void shouldReturn400ForInvalidPhoneOnUpdate() throws Exception {
        mockMvc.perform(patch("/v1/merchant/stores/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "phone": "invalid",
                      "addressLine": "addr",
                      "district": "dist",
                      "city": "city",
                      "pickupPolicyText": "policy"
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenUpdatingNonExistentStore() throws Exception {
        when(merchantStoreService.updateStore(eq(999L), any()))
            .thenThrow(new ResourceNotFoundException("Store not found: 999"));

        mockMvc.perform(patch("/v1/merchant/stores/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "phone": "+100551112233",
                      "addressLine": "addr",
                      "district": "dist",
                      "city": "city",
                      "pickupPolicyText": "policy"
                    }
                    """))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldGetPickupSlots() throws Exception {
        when(merchantStoreService.getPickupSlots(4L)).thenReturn(List.of(
            new PickupSlotResponse(1L, DayOfWeek.MONDAY, "18:00", "21:00"),
            new PickupSlotResponse(2L, DayOfWeek.FRIDAY, "17:00", "20:00")
        ));

        mockMvc.perform(get("/v1/merchant/stores/4/pickup-slots"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].dayOfWeek").value("MONDAY"))
            .andExpect(jsonPath("$[1].dayOfWeek").value("FRIDAY"));
    }

    @Test
    void shouldReturnEmptyPickupSlotsList() throws Exception {
        when(merchantStoreService.getPickupSlots(5L)).thenReturn(List.of());

        mockMvc.perform(get("/v1/merchant/stores/5/pickup-slots"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }
}
