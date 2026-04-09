package com.foodrescue.app.payments.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.payments.dto.IyzicoCallbackRequest;
import com.foodrescue.app.payments.dto.IyzicoCallbackResponse;
import com.foodrescue.app.payments.dto.PaymentInitRequest;
import com.foodrescue.app.payments.dto.PaymentInitResponse;
import com.foodrescue.app.payments.service.InitPaymentCommand;
import com.foodrescue.app.payments.service.IyzicoPaymentService;
import com.foodrescue.app.payments.service.ProcessPaymentCallbackCommand;
import com.foodrescue.app.shared.audit.AuditLogService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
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
@RequestMapping("/v1/payments/iyzico")
@Tag(name = "Payments", description = "Odeme islemleri (Iyzico)")
public class IyzicoPaymentController {

    private static final Logger log = LoggerFactory.getLogger(IyzicoPaymentController.class);
    private final IyzicoPaymentService iyzicoPaymentService;
    private final AuditLogService auditLogService;

    public IyzicoPaymentController(IyzicoPaymentService iyzicoPaymentService, AuditLogService auditLogService) {
        this.iyzicoPaymentService = iyzicoPaymentService;
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Odeme baslatma (checkout URL olustur)")
    @PostMapping("/init")
    public PaymentInitResponse init(
        @RequestHeader("Idempotency-Key") @NotBlank @jakarta.validation.constraints.Size(max = 256) String idempotencyKey,
        @RequestBody @Valid PaymentInitRequest request,
        HttpServletRequest httpRequest
    ) {
        Long customerUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.customerUserId(),
            "customerUserId"
        );
        if (customerUserId == null) {
            throw new UnauthorizedException("Missing customerUserId");
        }

        PaymentInitResponse response = iyzicoPaymentService.initPayment(new InitPaymentCommand(
            request.orderId(),
            customerUserId,
            idempotencyKey.trim()
        ));

        auditLogService.log(
            customerUserId,
            "PAYMENT_INITIATED",
            "ORDER",
            String.valueOf(request.orderId()),
            httpRequest.getRemoteAddr(),
            "{\"provider\":\"IYZICO\"}"
        );

        return response;
    }

    @Operation(summary = "Iyzico odeme callback (webhook)")
    @SecurityRequirements
    @PostMapping("/callback")
    public IyzicoCallbackResponse callback(
        @RequestHeader("X-Iyzico-Signature") @NotBlank String signature,
        @RequestHeader(value = "X-Iyzico-Timestamp", required = false) String timestampHeader,
        @RequestBody @Valid IyzicoCallbackRequest request,
        HttpServletRequest httpRequest
    ) {
        // Replay protection: reject callbacks older than 5 minutes
        if (timestampHeader != null && !timestampHeader.isBlank()) {
            try {
                long callbackEpochMs = Long.parseLong(timestampHeader.trim());
                long ageMs = System.currentTimeMillis() - callbackEpochMs;
                if (ageMs > 300_000 || ageMs < -60_000) {
                    log.warn("PAYMENT_CALLBACK_REPLAY_REJECTED: orderId={}, ageMs={}", request.orderId(), ageMs);
                    throw new UnauthorizedException("Callback timestamp out of acceptable window");
                }
            } catch (NumberFormatException ignored) {
                // Non-numeric timestamp header — skip validation
            }
        }
        try {
            IyzicoCallbackResponse response = iyzicoPaymentService.processCallback(new ProcessPaymentCallbackCommand(
                request.orderId(),
                request.idempotencyKey().trim(),
                request.providerReference().trim(),
                request.status(),
                request.rawPayload(),
                signature.trim()
            ));

            auditLogService.log(
                null,
                "PAYMENT_CALLBACK_" + response.paymentStatus().name(),
                "ORDER",
                String.valueOf(request.orderId()),
                httpRequest.getRemoteAddr(),
                AuditLogService.toJson(Map.of("processed", true, "status", response.paymentStatus().name()))
            );
            return response;
        } catch (RuntimeException ex) {
            auditLogService.log(
                null,
                "PAYMENT_CALLBACK_FAILED",
                "ORDER",
                String.valueOf(request.orderId()),
                httpRequest.getRemoteAddr(),
                AuditLogService.toJson(Map.of("processed", false, "error", "callback_processing_failed"))
            );
            throw ex;
        }
    }
}
