package com.foodrescue.app.orders.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.orders.dto.MerchantOrderResponse;
import com.foodrescue.app.orders.dto.MerchantDailySalesSummaryResponse;
import com.foodrescue.app.orders.dto.RedeemOrderRequest;
import com.foodrescue.app.orders.dto.RedeemOrderResponse;
import com.foodrescue.app.orders.service.OrderLifecycleService;
import com.foodrescue.app.orders.service.RedeemOrderCommand;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import com.foodrescue.app.shared.security.MerchantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/merchant/orders")
@Tag(name = "Merchant Orders", description = "Merchant siparis yonetimi")
public class MerchantOrderController {

    private final OrderLifecycleService orderLifecycleService;
    private final MerchantAccessService merchantAccessService;

    public MerchantOrderController(OrderLifecycleService orderLifecycleService, MerchantAccessService merchantAccessService) {
        this.orderLifecycleService = orderLifecycleService;
        this.merchantAccessService = merchantAccessService;
    }

    @Operation(summary = "Magaza siparislerini listele")
    @GetMapping
    public List<MerchantOrderResponse> listMerchantOrders(@RequestParam @Positive Long storeId) {
        assertMerchantAccess(storeId);
        return orderLifecycleService.getMerchantOrders(storeId);
    }

    @Operation(summary = "Gunluk satis ozeti getir")
    @GetMapping("/summary")
    public List<MerchantDailySalesSummaryResponse> dailySalesSummary(
        @RequestParam @Positive Long storeId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        assertMerchantAccess(storeId);
        return orderLifecycleService.getDailySalesSummary(storeId, fromDate, toDate);
    }

    @Operation(summary = "Siparisi teslim et (redeem)")
    @PostMapping("/{orderId}/redeem")
    public RedeemOrderResponse redeemOrder(
        @PathVariable @Positive Long orderId,
        @RequestBody @Valid RedeemOrderRequest request
    ) {
        assertMerchantAccess(request.storeId());
        return orderLifecycleService.redeem(orderId, new RedeemOrderCommand(
            request.storeId(),
            request.pickupCode(),
            request.pickupQrToken()
        ));
    }

    private void assertMerchantAccess(Long storeId) {
        Long actorUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            null,
            "userId"
        );
        if (actorUserId == null) {
            throw new UnauthorizedException("Missing actor user_id claim");
        }
        merchantAccessService.assertStoreAccess(actorUserId, storeId);
    }
}
