package com.foodrescue.app.notifications.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.notifications.dto.NotificationPreferencesResponse;
import com.foodrescue.app.notifications.service.NotificationPreferencesService;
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

@WebMvcTest(NotificationPreferencesController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class NotificationPreferencesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationPreferencesService notificationPreferencesService;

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
    void shouldUpdatePreferences() throws Exception {
        when(notificationPreferencesService.updatePreferences(org.mockito.ArgumentMatchers.eq(101L), org.mockito.ArgumentMatchers.any()))
            .thenReturn(new NotificationPreferencesResponse(101L, true, false));

        mockMvc.perform(patch("/v1/notification-preferences")
                .queryParam("customerUserId", "101")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "favoriteStorePushEnabled": true,
                      "digestEnabled": false
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.digestEnabled").value(false));
    }

    @Test
    void shouldRejectMissingPreferenceFields() throws Exception {
        mockMvc.perform(patch("/v1/notification-preferences")
                .queryParam("customerUserId", "101")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }
}
