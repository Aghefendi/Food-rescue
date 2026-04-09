package com.foodrescue.app.notifications.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.notifications.dto.DeviceRegistrationRequest;
import com.foodrescue.app.notifications.dto.DeviceRegistrationResponse;
import com.foodrescue.app.notifications.dto.InvalidDeviceTokensCleanupRequest;
import com.foodrescue.app.notifications.dto.InvalidDeviceTokensCleanupResponse;
import com.foodrescue.app.notifications.service.DeviceTokenService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.Valid;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/devices")
@Tag(name = "Notifications", description = "Bildirim cihaz ve tercih yonetimi")
public class DeviceController {

    private final DeviceTokenService deviceTokenService;

    public DeviceController(DeviceTokenService deviceTokenService) {
        this.deviceTokenService = deviceTokenService;
    }

    @Operation(summary = "Push bildirim cihazi kaydet")
    @PostMapping
    public DeviceRegistrationResponse register(@RequestBody @Valid DeviceRegistrationRequest request) {
        Long userId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            request.userId(),
            "userId"
        );
        if (userId == null) {
            throw new UnauthorizedException("Missing userId");
        }

        return deviceTokenService.registerDeviceToken(userId, request.token(), request.platform());
    }

    @Operation(summary = "Gecersiz cihaz tokenlarini temizle")
    @PostMapping("/cleanup-invalid")
    public InvalidDeviceTokensCleanupResponse cleanupInvalid(@RequestBody @Valid InvalidDeviceTokensCleanupRequest request) {
        return deviceTokenService.cleanupInvalidTokens(request.tokens());
    }
}
