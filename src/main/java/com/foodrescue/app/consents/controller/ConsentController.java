package com.foodrescue.app.consents.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.consents.dto.ConsentRecordResponse;
import com.foodrescue.app.consents.dto.RecordConsentRequest;
import com.foodrescue.app.consents.service.ConsentService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/consents")
@Tag(name = "Consents", description = "KVKK/GDPR onay kayitlari")
public class ConsentController {

    private final ConsentService consentService;

    public ConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @Operation(summary = "Onay kaydi olustur")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsentRecordResponse recordConsent(@RequestBody @Valid RecordConsentRequest request) {
        Long userId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.userId(),
            "userId"
        );
        if (userId == null) {
            throw new UnauthorizedException("Missing userId");
        }

        RecordConsentRequest effectiveRequest = new RecordConsentRequest(
            userId,
            request.consentType(),
            request.granted(),
            request.legalTextVersion()
        );
        return consentService.recordConsent(effectiveRequest);
    }

    @Operation(summary = "Onay kayitlarini listele")
    @GetMapping
    public List<ConsentRecordResponse> listConsents(@RequestParam(required = false) @Positive Long userId) {
        Long effectiveUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            userId,
            "userId"
        );
        if (effectiveUserId == null) {
            throw new UnauthorizedException("Missing userId");
        }

        return consentService.listConsents(effectiveUserId);
    }
}
