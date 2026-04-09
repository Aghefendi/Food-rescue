package com.foodrescue.app.stores.controller;

import com.foodrescue.app.shared.audit.AuditLogResponse;
import com.foodrescue.app.shared.audit.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/admin/audit-logs")
@Tag(name = "Admin Audit", description = "Denetim kayitlari")
public class AdminAuditLogController {

    private final AuditLogService auditLogService;

    public AdminAuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Son denetim kayitlarini getir")
    @GetMapping
    public List<AuditLogResponse> latest(@RequestParam(defaultValue = "100") @Positive int limit) {
        return auditLogService.latest(limit);
    }
}
