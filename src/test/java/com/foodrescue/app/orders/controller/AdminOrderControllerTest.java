package com.foodrescue.app.orders.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.AdminRefundOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminOrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminOrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderLifecycleService orderLifecycleService;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void shouldRefundOrder() throws Exception {
        when(orderLifecycleService.refund(any(), any())).thenReturn(new AdminRefundOrderResponse(
            81L,
            OrderStatus.PAID_RESERVED,
            OrderStatus.REFUNDED,
            "REFUNDED",
            "CUSTOMER_COMPLAINT",
            OffsetDateTime.parse("2026-04-08T11:00:00Z")
        ));

        mockMvc.perform(post("/v1/admin/orders/81/refund")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "reason": "CUSTOMER_COMPLAINT"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderId").value(81))
            .andExpect(jsonPath("$.status").value("REFUNDED"));
    }

    @Test
    void shouldRejectRefundWhenReasonMissing() throws Exception {
        mockMvc.perform(post("/v1/admin/orders/81/refund")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }
}
