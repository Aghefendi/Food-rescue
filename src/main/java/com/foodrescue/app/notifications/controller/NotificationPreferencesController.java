package com.foodrescue.app.notifications.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.notifications.dto.NotificationPreferencesResponse;
import com.foodrescue.app.notifications.dto.NotificationPreferencesUpdateRequest;
import com.foodrescue.app.notifications.service.NotificationPreferencesService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/notification-preferences")
@Tag(name = "Notification Preferences", description = "Bildirim tercihleri")
public class NotificationPreferencesController {

    private final NotificationPreferencesService notificationPreferencesService;

    public NotificationPreferencesController(NotificationPreferencesService notificationPreferencesService) {
        this.notificationPreferencesService = notificationPreferencesService;
    }

    @Operation(summary = "Bildirim tercihlerini guncelle")
    @PatchMapping
    public NotificationPreferencesResponse updatePreferences(
        @RequestParam(required = false) @Positive Long customerUserId,
        @RequestBody @Valid NotificationPreferencesUpdateRequest request
    ) {
        return notificationPreferencesService.updatePreferences(resolveCustomerUserId(customerUserId), request);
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
