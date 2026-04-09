package com.foodrescue.app.bags.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.bags.domain.BatchStatus;
import com.foodrescue.app.bags.dto.BatchResponse;
import com.foodrescue.app.bags.service.MerchantBatchService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.security.MerchantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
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

@WebMvcTest(MerchantBatchController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class MerchantBatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MerchantBatchService merchantBatchService;

    @MockBean
    private MerchantAccessService merchantAccessService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
            .header("alg", "HS256")
            .claim("user_id", 101L)
            .claim("roles", List.of("MERCHANT"))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void shouldCreateBatch() throws Exception {
        when(merchantBatchService.createBatch(any())).thenReturn(sampleResponse(BatchStatus.DRAFT));

        mockMvc.perform(post("/v1/merchant/batches")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "storeId": 1,
                      "title": "Aksam Paket",
                      "description": "Gun sonu surpriz",
                      "estimatedRetailValue": 180,
                      "salePrice": 69.90,
                      "currency": "TRY",
                      "stockTotal": 5,
                      "pickupStartAt": "2099-04-07T18:00:00Z",
                      "pickupEndAt": "2099-04-07T20:00:00Z",
                      "saleEndAt": "2099-04-07T17:30:00Z",
                      "foodSafetyDisclaimer": "Alerjen bilgilerini gorevliden isteyin",
                      "allergenNote": "Gluten",
                      "createdBy": 101
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void shouldRejectInvalidBatchPayload() throws Exception {
        mockMvc.perform(post("/v1/merchant/batches")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "storeId": 1,
                      "title": "",
                      "estimatedRetailValue": 0,
                      "salePrice": 0,
                      "currency": "TR",
                      "stockTotal": 0,
                      "pickupStartAt": "2026-04-07T18:00:00Z",
                      "pickupEndAt": "2026-04-07T17:00:00Z",
                      "saleEndAt": "2026-04-07T19:00:00Z",
                      "foodSafetyDisclaimer": "",
                      "createdBy": 0
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void shouldReturnConflictWhenPublishInvalid() throws Exception {
        when(merchantBatchService.publishBatch(12L)).thenThrow(new ConflictException("Store must be ACTIVE to publish batch"));

        mockMvc.perform(post("/v1/merchant/batches/12/publish"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Operation conflict"));
    }

    @Test
    void shouldUpdateBatch() throws Exception {
        when(merchantBatchService.updateBatch(eq(10L), any())).thenReturn(sampleResponse(BatchStatus.DRAFT));

        mockMvc.perform(patch("/v1/merchant/batches/10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "Updated Paket",
                      "estimatedRetailValue": 200,
                      "salePrice": 79.90,
                      "currency": "TRY",
                      "stockTotal": 8,
                                            "pickupStartAt": "2099-04-07T18:00:00Z",
                                            "pickupEndAt": "2099-04-07T20:00:00Z",
                                            "saleEndAt": "2099-04-07T17:30:00Z",
                      "foodSafetyDisclaimer": "Updated disclaimer"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void shouldReturn404WhenUpdatingNonExistentBatch() throws Exception {
        when(merchantBatchService.updateBatch(eq(999L), any()))
            .thenThrow(new ResourceNotFoundException("Batch not found: 999"));

        mockMvc.perform(patch("/v1/merchant/batches/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "T",
                      "estimatedRetailValue": 100,
                      "salePrice": 50,
                      "currency": "TRY",
                      "stockTotal": 1,
                                            "pickupStartAt": "2099-04-07T18:00:00Z",
                                            "pickupEndAt": "2099-04-07T20:00:00Z",
                                            "saleEndAt": "2099-04-07T17:30:00Z",
                      "foodSafetyDisclaimer": "D"
                    }
                    """))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldPauseBatch() throws Exception {
        when(merchantBatchService.pauseBatch(10L)).thenReturn(sampleResponse(BatchStatus.PAUSED));

        mockMvc.perform(post("/v1/merchant/batches/10/pause"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAUSED"));
    }

    @Test
    void shouldReturn409WhenPausingNonPublishedBatch() throws Exception {
        when(merchantBatchService.pauseBatch(10L))
            .thenThrow(new ConflictException("Only PUBLISHED batch can be paused"));

        mockMvc.perform(post("/v1/merchant/batches/10/pause"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Operation conflict"));
    }

    @Test
    void shouldReturn404WhenPausingNonExistentBatch() throws Exception {
        when(merchantBatchService.pauseBatch(999L))
            .thenThrow(new ResourceNotFoundException("Batch not found: 999"));

        mockMvc.perform(post("/v1/merchant/batches/999/pause"))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldListStoreBatches() throws Exception {
        when(merchantBatchService.listStoreBatches(1L)).thenReturn(List.of(
            sampleResponse(BatchStatus.PUBLISHED),
            sampleResponse(BatchStatus.DRAFT)
        ));

        mockMvc.perform(get("/v1/merchant/batches").param("storeId", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnEmptyBatchList() throws Exception {
        when(merchantBatchService.listStoreBatches(2L)).thenReturn(List.of());

        mockMvc.perform(get("/v1/merchant/batches").param("storeId", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldReturn404WhenListingBatchesForNonExistentStore() throws Exception {
        when(merchantBatchService.listStoreBatches(999L))
            .thenThrow(new ResourceNotFoundException("Store not found: 999"));

        mockMvc.perform(get("/v1/merchant/batches").param("storeId", "999"))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldPublishBatchSuccessfully() throws Exception {
        when(merchantBatchService.publishBatch(10L)).thenReturn(sampleResponse(BatchStatus.PUBLISHED));

        mockMvc.perform(post("/v1/merchant/batches/10/publish"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    private BatchResponse sampleResponse(BatchStatus status) {
        return new BatchResponse(
            10L,
            1L,
            status,
            "Aksam Paket",
            "Test aciklama",
            BigDecimal.valueOf(69.90),
            BigDecimal.valueOf(180),
            "TRY",
            5,
            0,
            0,
            0,
            OffsetDateTime.parse("2026-04-07T18:00:00Z"),
            OffsetDateTime.parse("2026-04-07T20:00:00Z"),
            OffsetDateTime.parse("2026-04-07T17:30:00Z"),
            "Alerjen bilgilerini gorevliden isteyin",
            "Gluten",
            2L,
            OffsetDateTime.parse("2026-04-07T12:00:00Z")
        );
    }
}
