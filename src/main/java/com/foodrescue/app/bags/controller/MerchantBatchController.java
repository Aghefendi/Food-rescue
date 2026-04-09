package com.foodrescue.app.bags.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.bags.dto.BatchCreateRequest;
import com.foodrescue.app.bags.dto.BatchResponse;
import com.foodrescue.app.bags.dto.BatchUpdateRequest;
import com.foodrescue.app.bags.service.MerchantBatchService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import com.foodrescue.app.shared.security.MerchantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/merchant/batches")
@Tag(name = "Merchant Batches", description = "Merchant surpriz paket yonetimi")
public class MerchantBatchController {

    private final MerchantBatchService merchantBatchService;
    private final MerchantAccessService merchantAccessService;

    public MerchantBatchController(
        MerchantBatchService merchantBatchService,
        MerchantAccessService merchantAccessService
    ) {
        this.merchantBatchService = merchantBatchService;
        this.merchantAccessService = merchantAccessService;
    }

    @Operation(summary = "Yeni surpriz paket olustur")
    @PostMapping
    public BatchResponse createBatch(@RequestBody @Valid BatchCreateRequest request) {
        Long actorUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.createdBy(),
            "createdBy"
        );
        if (actorUserId == null) {
            throw new UnauthorizedException("Missing createdBy");
        }

        merchantAccessService.assertStoreAccess(actorUserId, request.storeId());

        BatchCreateRequest effectiveRequest = new BatchCreateRequest(
            request.storeId(),
            request.title(),
            request.description(),
            request.estimatedRetailValue(),
            request.salePrice(),
            request.currency(),
            request.stockTotal(),
            request.pickupStartAt(),
            request.pickupEndAt(),
            request.saleEndAt(),
            request.foodSafetyDisclaimer(),
            request.allergenNote(),
            actorUserId
        );
        return merchantBatchService.createBatch(effectiveRequest);
    }

    @Operation(summary = "Surpriz paketi guncelle")
    @PatchMapping("/{batchId}")
    public BatchResponse updateBatch(@PathVariable @Positive Long batchId, @RequestBody @Valid BatchUpdateRequest request) {
        assertBatchAccess(batchId);
        return merchantBatchService.updateBatch(batchId, request);
    }

    @Operation(summary = "Surpriz paketi yayinla")
    @PostMapping("/{batchId}/publish")
    public BatchResponse publishBatch(@PathVariable @Positive Long batchId) {
        assertBatchAccess(batchId);
        return merchantBatchService.publishBatch(batchId);
    }

    @Operation(summary = "Surpriz paketi duraklat")
    @PostMapping("/{batchId}/pause")
    public BatchResponse pauseBatch(@PathVariable @Positive Long batchId) {
        assertBatchAccess(batchId);
        return merchantBatchService.pauseBatch(batchId);
    }

    @Operation(summary = "Magaza paketlerini listele")
    @GetMapping
    public List<BatchResponse> listStoreBatches(@RequestParam @Positive Long storeId) {
        assertStoreAccess(storeId);
        return merchantBatchService.listStoreBatches(storeId);
    }

    private void assertBatchAccess(Long batchId) {
        Long actorUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            null,
            "userId"
        );
        if (actorUserId == null) {
            throw new UnauthorizedException("Missing actor user_id claim");
        }
        merchantAccessService.assertBatchAccess(actorUserId, batchId);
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
