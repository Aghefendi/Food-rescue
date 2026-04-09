package com.foodrescue.app.stores.controller;

import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.security.ActorClaims;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.AdminRejectStoreRequest;
import com.foodrescue.app.stores.dto.AdminRejectStoreResponse;
import com.foodrescue.app.stores.dto.MerchantApplicationResponse;
import com.foodrescue.app.stores.service.AdminStoreService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/admin/stores")
@Tag(name = "Admin Stores", description = "Admin magaza onay/red islemleri")
public class AdminStoreController {

    private final AdminStoreService adminStoreService;
    private final AuditLogService auditLogService;

    public AdminStoreController(AdminStoreService adminStoreService, AuditLogService auditLogService) {
        this.adminStoreService = adminStoreService;
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Bekleyen basvurulari listele")
    @GetMapping("/pending-applications")
    public List<MerchantApplicationResponse> getPendingApplications() {
        return adminStoreService.getPendingApplications();
    }

    @Operation(summary = "Magaza basvurusunu onayla")
    @PostMapping("/{storeId}/approve")
    public AdminApproveStoreResponse approveStore(
        @PathVariable @Positive Long storeId,
        HttpServletRequest request
    ) {
        Long actorUserId = ActorClaims.resolveActorUserId(SecurityContextHolder.getContext().getAuthentication());
        AdminApproveStoreResponse response = adminStoreService.approveStore(storeId);
        auditLogService.log(
            actorUserId,
            "ADMIN_STORE_APPROVED",
            "STORE",
            String.valueOf(storeId),
            request.getRemoteAddr(),
            "{\"merchantStatus\":\"ACTIVE\"}"
        );
        return response;
    }

    @Operation(summary = "Magaza basvurusunu reddet")
    @PostMapping("/{storeId}/reject")
    public AdminRejectStoreResponse rejectStore(
        @PathVariable @Positive Long storeId,
        @RequestBody @Valid AdminRejectStoreRequest body,
        HttpServletRequest request
    ) {
        Long actorUserId = ActorClaims.resolveActorUserId(SecurityContextHolder.getContext().getAuthentication());
        AdminRejectStoreResponse response = adminStoreService.rejectStore(storeId, body);
        auditLogService.log(
            actorUserId,
            "ADMIN_STORE_REJECTED",
            "STORE",
            String.valueOf(storeId),
            request.getRemoteAddr(),
            AuditLogService.toJson(Map.of("merchantStatus", "REJECTED", "reason", body.reason()))
        );
        return response;
    }
}
