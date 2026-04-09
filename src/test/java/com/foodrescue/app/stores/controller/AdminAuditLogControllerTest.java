package com.foodrescue.app.stores.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.shared.audit.AuditLogResponse;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminAuditLogController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminAuditLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void shouldReturnLatestAuditLogs() throws Exception {
        when(auditLogService.latest(50)).thenReturn(List.of(
            new AuditLogResponse(
                1L,
                9L,
                "ADMIN_STORE_APPROVED",
                "STORE",
                "11",
                "127.0.0.1",
                "{\"merchantStatus\":\"ACTIVE\"}",
                OffsetDateTime.parse("2026-04-08T09:00:00Z")
            )
        ));

        mockMvc.perform(get("/v1/admin/audit-logs").queryParam("limit", "50"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].action").value("ADMIN_STORE_APPROVED"));
    }
}
