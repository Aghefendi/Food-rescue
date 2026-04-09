package com.foodrescue.app.stores.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.AdminRejectStoreRequest;
import com.foodrescue.app.stores.dto.AdminRejectStoreResponse;
import com.foodrescue.app.stores.dto.MerchantApplicationResponse;
import com.foodrescue.app.stores.service.AdminStoreService;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminStoreController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminStoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminStoreService adminStoreService;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void shouldReturnPendingApplications() throws Exception {
        when(adminStoreService.getPendingApplications()).thenReturn(List.of(
            new MerchantApplicationResponse(2L, "Lezzet Kafe", "Adana", "Cukurova", OffsetDateTime.now())
        ));

        mockMvc.perform(get("/v1/admin/stores/pending-applications"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].storeId").value(2))
            .andExpect(jsonPath("$[0].displayName").value("Lezzet Kafe"));
    }

    @Test
    void shouldApproveStore() throws Exception {
        when(adminStoreService.approveStore(anyLong())).thenReturn(new AdminApproveStoreResponse(
            5L,
            StoreStatus.ACTIVE,
            OffsetDateTime.parse("2026-04-06T10:00:00Z")
        ));

        mockMvc.perform(post("/v1/admin/stores/5/approve"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeId").value(5))
            .andExpect(jsonPath("$.merchantStatus").value("ACTIVE"));
    }

    @Test
    void shouldRejectStore() throws Exception {
        when(adminStoreService.rejectStore(eq(7L), any(AdminRejectStoreRequest.class)))
            .thenReturn(new AdminRejectStoreResponse(7L, StoreStatus.REJECTED, "Missing food license", OffsetDateTime.now()));

        mockMvc.perform(post("/v1/admin/stores/7/reject")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"reason": "Missing food license"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeId").value(7))
            .andExpect(jsonPath("$.merchantStatus").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Missing food license"));
    }

    @Test
    void shouldReturn400WhenRejectReasonMissing() throws Exception {
        mockMvc.perform(post("/v1/admin/stores/7/reject")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenApprovingNonExistentStore() throws Exception {
        when(adminStoreService.approveStore(999L))
            .thenThrow(new ResourceNotFoundException("Store not found: 999"));

        mockMvc.perform(post("/v1/admin/stores/999/approve"))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn409WhenApprovingAlreadyActiveStore() throws Exception {
        when(adminStoreService.approveStore(5L))
            .thenThrow(new ConflictException("Store must be in PENDING_APPROVAL status"));

        mockMvc.perform(post("/v1/admin/stores/5/approve"))
            .andExpect(status().isConflict());
    }
}
