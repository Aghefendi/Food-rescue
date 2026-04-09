package com.foodrescue.app.auth.controller;

import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.dto.FirebaseAuthRequest;
import com.foodrescue.app.auth.service.FirebaseAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/auth")
@ConditionalOnProperty(name = "firebase.project-id")
@Tag(name = "Auth", description = "Firebase kimlik dogrulama")
public class FirebaseAuthController {

    private final FirebaseAuthService firebaseAuthService;

    public FirebaseAuthController(FirebaseAuthService firebaseAuthService) {
        this.firebaseAuthService = firebaseAuthService;
    }

    @Operation(summary = "Firebase ID token ile giris yap / kayit ol")
    @SecurityRequirements
    @PostMapping("/firebase")
    public AuthVerifyResponse authenticateWithFirebase(@RequestBody @Valid FirebaseAuthRequest request) {
        return firebaseAuthService.authenticate(request);
    }
}
