package com.foodrescue.app.notifications.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.notifications.dto.DeviceRegistrationResponse;
import com.foodrescue.app.notifications.service.DeviceTokenService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DeviceController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class DeviceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DeviceTokenService deviceTokenService;

    @BeforeEach
    void setUpSecurityContext() {
        Jwt jwt = new Jwt("mock-token", Instant.now(), Instant.now().plusSeconds(3600),
            Map.of("alg", "HS256"),
            Map.of("user_id", 101L, "sub", "101"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRegisterDevice() throws Exception {
        when(deviceTokenService.registerDeviceToken(any(), any(), any()))
            .thenReturn(new DeviceRegistrationResponse(101L, "web-token-1", "WEB_PUSH", true));

        mockMvc.perform(post("/v1/devices")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "userId": 101,
                      "token": "web-token-1",
                      "platform": "WEB_PUSH"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(true));
    }

        @Test
        void shouldCleanupInvalidTokens() throws Exception {
          when(deviceTokenService.cleanupInvalidTokens(any()))
            .thenReturn(new com.foodrescue.app.notifications.dto.InvalidDeviceTokensCleanupResponse(2));

          mockMvc.perform(post("/v1/devices/cleanup-invalid")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                {
                  "tokens": ["bad-token-1", "bad-token-2"]
                }
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deactivatedCount").value(2));
        }

    @Test
    void shouldRejectInvalidDevicePayload() throws Exception {
        mockMvc.perform(post("/v1/devices")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "userId": 0,
                      "token": "",
                      "platform": ""
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }
}
