package com.foodrescue.app.orders.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.orders.dto.AdminRefundOrderRequest;
import com.foodrescue.app.orders.dto.AdminRefundOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/admin/orders")
@Tag(name = "Admin Orders", description = "Admin siparis islemleri")
public class AdminOrderController {

    private final OrderLifecycleService orderLifecycleService;
    private final AuditLogService auditLogService;

    public AdminOrderController(OrderLifecycleService orderLifecycleService, AuditLogService auditLogService) {
        this.orderLifecycleService = orderLifecycleService;
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Siparis iadesi yap")
    @PostMapping("/{orderId}/refund")
    public AdminRefundOrderResponse refundOrder(
        @PathVariable @Positive Long orderId,
        @RequestBody @Valid AdminRefundOrderRequest request,
        HttpServletRequest httpRequest
    ) {
        Long actorUserId = ActorClaims.resolveActorUserId(SecurityContextHolder.getContext().getAuthentication());
        AdminRefundOrderResponse response = orderLifecycleService.refund(orderId, request.reason());

        auditLogService.log(
            actorUserId,
            "ADMIN_ORDER_REFUNDED",
            "ORDER",
            String.valueOf(orderId),
            httpRequest.getRemoteAddr(),
            AuditLogService.toJson(Map.of("fromStatus", response.previousStatus().name(), "toStatus", response.status().name()))
        );

        return response;
    }
}
