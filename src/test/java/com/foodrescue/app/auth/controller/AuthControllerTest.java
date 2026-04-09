package com.foodrescue.app.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.auth.dto.AuthLoginResponse;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.service.MockAuthService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.security.ActorRole;
import java.time.OffsetDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@org.springframework.test.context.TestPropertySource(properties = "security.auth.mock.enabled=true")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MockAuthService mockAuthService;

    @Test
    void shouldStartMockLogin() throws Exception {
        when(mockAuthService.login(any())).thenReturn(new AuthLoginResponse(
            "login-123",
            "000000",
            OffsetDateTime.parse("2026-04-06T00:05:00Z"),
            "OTP generated for mock login"
        ));

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "phoneE164": "+100551112233",
                      "userId": 77,
                      "roles": ["MERCHANT"]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.loginId").value("login-123"))
            .andExpect(jsonPath("$.otpHint").value("000000"));
    }

    @Test
    void shouldReturnBadRequestForInvalidPhone() throws Exception {
        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "phoneE164": "123",
                      "roles": ["MERCHANT"]
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void shouldVerifyOtpAndReturnAccessToken() throws Exception {
        when(mockAuthService.verify(any())).thenReturn(new AuthVerifyResponse(
            "access-token",
            "Bearer",
            43_200L,
            77L,
            Set.of(ActorRole.MERCHANT)
        ));

        mockMvc.perform(post("/auth/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "loginId": "login-123",
                      "otpCode": "000000"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.userId").value(77));
    }
}
