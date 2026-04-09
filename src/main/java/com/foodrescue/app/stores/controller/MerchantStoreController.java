package com.foodrescue.app.stores.controller;

import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import com.foodrescue.app.shared.security.MerchantAccessService;
import com.foodrescue.app.stores.dto.MerchantOnboardingResponse;
import com.foodrescue.app.stores.dto.MerchantStoreOnboardingRequest;
import com.foodrescue.app.stores.dto.MerchantStoreUpdateRequest;
import com.foodrescue.app.stores.dto.PickupSlotResponse;
import com.foodrescue.app.stores.dto.PickupSlotsUpdateRequest;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.service.MerchantStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/merchant/stores")
@Tag(name = "Merchant Stores", description = "Merchant magaza yonetimi")
public class MerchantStoreController {

    private final MerchantStoreService merchantStoreService;
    private final MerchantAccessService merchantAccessService;
    private final AuditLogService auditLogService;

    public MerchantStoreController(
        MerchantStoreService merchantStoreService,
        MerchantAccessService merchantAccessService,
        AuditLogService auditLogService
    ) {
        this.merchantStoreService = merchantStoreService;
        this.merchantAccessService = merchantAccessService;
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Merchant'a ait magazalari listele")
    @GetMapping
    public List<StoreDetailResponse> listMyStores() {
        Long actorUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            null,
            "userId"
        );
        if (actorUserId == null) {
            throw new UnauthorizedException("Missing actor user_id claim");
        }
        return merchantStoreService.listMyStores(actorUserId);
    }

    @Operation(summary = "Yeni magaza basvurusu olustur")
    @PostMapping("/onboard")
    public MerchantOnboardingResponse onboard(
        @RequestBody @Valid MerchantStoreOnboardingRequest request,
        HttpServletRequest httpRequest
    ) {
        Long merchantUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.merchantUserId(),
            "merchantUserId"
        );
        if (merchantUserId == null) {
            throw new UnauthorizedException("Missing merchantUserId");
        }

        MerchantStoreOnboardingRequest effectiveRequest = new MerchantStoreOnboardingRequest(
            merchantUserId,
            request.legalName(),
            request.displayName(),
            request.category(),
            request.phone(),
            request.addressLine(),
            request.district(),
            request.city(),
            request.pickupPolicyText(),
            request.pickupSlots()
        );
        MerchantOnboardingResponse response = merchantStoreService.onboard(effectiveRequest);
        auditLogService.log(merchantUserId, "MERCHANT_STORE_ONBOARDED", "STORE",
            String.valueOf(response.storeId()), httpRequest.getRemoteAddr(), null);
        return response;
    }

    @Operation(summary = "Magaza profilini guncelle")
    @PatchMapping("/{storeId}")
    public StoreDetailResponse updateStore(
        @PathVariable @Positive Long storeId,
        @RequestBody @Valid MerchantStoreUpdateRequest request,
        HttpServletRequest httpRequest
    ) {
        assertStoreAccess(storeId);
        Long actorUserId = ActorClaims.resolveActorUserId(SecurityContextHolder.getContext().getAuthentication());
        StoreDetailResponse response = merchantStoreService.updateStore(storeId, request);
        auditLogService.log(actorUserId, "MERCHANT_STORE_UPDATED", "STORE",
            String.valueOf(storeId), httpRequest.getRemoteAddr(), null);
        return response;
    }

    @Operation(summary = "Magaza teslim saatlerini guncelle")
    @PutMapping("/{storeId}/pickup-slots")
    public List<PickupSlotResponse> replacePickupSlots(
        @PathVariable @Positive Long storeId,
        @RequestBody @Valid PickupSlotsUpdateRequest request
    ) {
        assertStoreAccess(storeId);
        return merchantStoreService.replacePickupSlots(storeId, request);
    }

    @Operation(summary = "Magaza teslim saatlerini listele")
    @GetMapping("/{storeId}/pickup-slots")
    public List<PickupSlotResponse> getPickupSlots(@PathVariable @Positive Long storeId) {
        assertStoreAccess(storeId);
        return merchantStoreService.getPickupSlots(storeId);
    }

    private void assertStoreAccess(Long storeId) {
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
