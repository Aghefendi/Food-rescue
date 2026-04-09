package com.foodrescue.app.consents.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.consents.dto.ConsentRecordResponse;
import com.foodrescue.app.consents.service.ConsentService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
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

@WebMvcTest(ConsentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ConsentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ConsentService consentService;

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
    void shouldRecordConsent() throws Exception {
        when(consentService.recordConsent(any())).thenReturn(new ConsentRecordResponse(
            7L,
            101L,
            "KVKK",
            true,
            "v1.0",
            OffsetDateTime.parse("2026-04-07T09:00:00Z")
        ));

        mockMvc.perform(post("/v1/consents")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "userId": 101,
                      "consentType": "KVKK",
                      "granted": true,
                      "legalTextVersion": "v1.0"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.consentType").value("KVKK"));
    }

    @Test
    void shouldListConsents() throws Exception {
        when(consentService.listConsents(101L)).thenReturn(List.of(
            new ConsentRecordResponse(
                8L,
                101L,
                "MARKETING_SMS",
                false,
                "v2.1",
                OffsetDateTime.parse("2026-04-08T11:00:00Z")
            )
        ));

        mockMvc.perform(get("/v1/consents").queryParam("userId", "101"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].consentType").value("MARKETING_SMS"))
            .andExpect(jsonPath("$[0].granted").value(false));
    }
}
