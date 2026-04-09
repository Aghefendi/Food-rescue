package com.foodrescue.app.orders.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.orders.dto.ReserveOrderRequest;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.orders.service.ReserveOrderCommand;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/orders")
@Tag(name = "Orders", description = "Musteri siparis islemleri")
public class OrderController {

    private final OrderReserveService orderReserveService;

    public OrderController(OrderReserveService orderReserveService) {
        this.orderReserveService = orderReserveService;
    }

    @Operation(summary = "Surpriz paket rezerve et")
    @PostMapping("/reserve")
    public ReserveOrderResponse reserve(
        @RequestHeader("Idempotency-Key") @NotBlank @jakarta.validation.constraints.Size(max = 256) String idempotencyKey,
        @RequestBody @Valid ReserveOrderRequest request
    ) {
        Long customerUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.customerUserId(),
            "customerUserId"
        );
        if (customerUserId == null) {
            throw new UnauthorizedException("Missing customerUserId");
        }

        return orderReserveService.reserve(new ReserveOrderCommand(
            request.batchId(),
            customerUserId,
            idempotencyKey.trim()
        ));
    }
}
