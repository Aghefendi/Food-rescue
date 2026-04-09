package com.foodrescue.app.discovery.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import com.foodrescue.app.discovery.service.DiscoveryService;
import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DiscoveryController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class DiscoveryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DiscoveryService discoveryService;

    @Test
    void shouldReturnNearbyBags() throws Exception {
        when(discoveryService.findNearby(
            eq(37.0),
            eq(35.3),
            eq(0),
            eq(20),
            eq(0),
            eq((String) null),
            eq((String) null),
            eq((BigDecimal) null)
        ))
            .thenReturn(List.of(
                new DiscoveryBagResponse(
                    1L,
                    5L,
                    "Tatli Kose",
                    "Sütlu Başlama Paketi",
                    "BAKERY",
                    BigDecimal.valueOf(89.90),
                    BigDecimal.valueOf(240.00),
                    OffsetDateTime.parse("2026-04-06T23:00:00Z"),
                    OffsetDateTime.parse("2026-04-06T18:00:00Z"),
                    OffsetDateTime.parse("2026-04-06T20:00:00Z"),
                    140.0,
                    37.0,
                    35.3
                )
            ));

        mockMvc.perform(get("/v1/bags/nearby")
                .param("lat", "37.0")
                .param("lng", "35.3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].storeDisplayName").value("Tatli Kose"))
            .andExpect(jsonPath("$[0].distanceMeters").value(140.0));
    }

    @Test
    void shouldApplyOptionalFilters() throws Exception {
        when(discoveryService.findNearby(
            eq(37.0),
            eq(35.3),
            eq(0),
            eq(20),
            eq(0),
            eq("bakery"),
            eq("adana"),
            eq(new BigDecimal("99.90"))
        )).thenReturn(List.of());

        mockMvc.perform(get("/v1/bags/nearby")
                .param("lat", "37.0")
                .param("lng", "35.3")
                .param("category", "bakery")
                .param("city", "adana")
                .param("maxSalePrice", "99.90"))
            .andExpect(status().isOk());
    }

    @Test
    void shouldReturnBadRequestForInvalidLat() throws Exception {
        mockMvc.perform(get("/v1/bags/nearby")
                .param("lat", "98.5")
                .param("lng", "35.3"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.details[0]", containsString("nearby.lat")));
    }
}
