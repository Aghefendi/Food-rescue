package com.foodrescue.app.payments.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.payments.dto.PaymentWebhookRecordResponse;
import com.foodrescue.app.payments.service.AdminPaymentWebhookService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/admin/payments/webhooks")
@Tag(name = "Admin Payments", description = "Admin odeme kayitlari")
public class AdminPaymentWebhookController {

    private final AdminPaymentWebhookService adminPaymentWebhookService;

    public AdminPaymentWebhookController(AdminPaymentWebhookService adminPaymentWebhookService) {
        this.adminPaymentWebhookService = adminPaymentWebhookService;
    }

    @Operation(summary = "Son webhook kayitlarini getir")
    @GetMapping
    public List<PaymentWebhookRecordResponse> latest(@RequestParam(defaultValue = "100") @Positive int limit) {
        return adminPaymentWebhookService.latest(limit);
    }
}
