package com.foodrescue.app.orders.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.orders.dto.ActiveOrderResponse;
import com.foodrescue.app.orders.dto.CancelOrderResponse;
import com.foodrescue.app.orders.dto.OrderHistoryResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/orders")
@Tag(name = "Orders", description = "Musteri siparis islemleri")
public class OrderLifecycleController {

    private final OrderLifecycleService orderLifecycleService;

    public OrderLifecycleController(OrderLifecycleService orderLifecycleService) {
        this.orderLifecycleService = orderLifecycleService;
    }

    @Operation(summary = "Aktif siparisleri listele")
    @GetMapping("/active")
    public List<ActiveOrderResponse> getActiveOrders(@RequestParam(required = false) @Positive Long customerUserId) {
        return orderLifecycleService.getActiveOrders(resolveCustomerUserId(customerUserId));
    }

    @Operation(summary = "Siparis gecmisini getir")
    @GetMapping("/history")
    public List<OrderHistoryResponse> getOrderHistory(@RequestParam(required = false) @Positive Long customerUserId) {
        return orderLifecycleService.getOrderHistory(resolveCustomerUserId(customerUserId));
    }

    @Operation(summary = "Siparisi iptal et")
    @PostMapping("/{orderId}/cancel")
    public CancelOrderResponse cancelOrder(
        @PathVariable @Positive Long orderId,
        @RequestParam(required = false) @Positive Long customerUserId
    ) {
        return orderLifecycleService.cancelOrder(orderId, resolveCustomerUserId(customerUserId));
    }

    private Long resolveCustomerUserId(Long requestedCustomerUserId) {
        Long customerUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            requestedCustomerUserId,
            "customerUserId"
        );
        if (customerUserId == null) {
            throw new UnauthorizedException("Missing customerUserId");
        }

        return customerUserId;
    }
}
