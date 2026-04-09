package com.foodrescue.app.notifications.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.notifications.dto.FavoriteStoreResponse;
import com.foodrescue.app.notifications.service.FavoriteStoreService;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FavoriteStoreController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class FavoriteStoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FavoriteStoreService favoriteStoreService;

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
    void shouldAddFavoriteStore() throws Exception {
        when(favoriteStoreService.addFavoriteStore(101L, 11L)).thenReturn(new FavoriteStoreResponse(101L, 11L, true));

        mockMvc.perform(post("/v1/favorites/11").queryParam("customerUserId", "101"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.favorited").value(true));
    }

    @Test
    void shouldRemoveFavoriteStore() throws Exception {
        when(favoriteStoreService.removeFavoriteStore(101L, 11L)).thenReturn(new FavoriteStoreResponse(101L, 11L, false));

        mockMvc.perform(delete("/v1/favorites/11").queryParam("customerUserId", "101"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.favorited").value(false));
    }
}
