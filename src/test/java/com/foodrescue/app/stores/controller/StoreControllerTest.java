package com.foodrescue.app.stores.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodrescue.app.shared.exception.GlobalExceptionHandler;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.service.StoreService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StoreController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class StoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StoreService storeService;

    @Test
    void shouldReturnStoreDetails() throws Exception {
        when(storeService.getStoreDetail(7L)).thenReturn(new StoreDetailResponse(
            7L,
            "Lezzet Kafe",
            "CAFE",
            "+100551234567",
            "Turgut Ozal Bul. 3",
            "Cukurova",
            "Adana",
            StoreStatus.ACTIVE,
            "Pickup zamani 18:00-21:00"
        ));

        mockMvc.perform(get("/v1/stores/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.displayName").value("Lezzet Kafe"));
    }

    @Test
    void shouldReturnNotFoundWhenStoreMissing() throws Exception {
        when(storeService.getStoreDetail(404L)).thenThrow(new ResourceNotFoundException("Store not found: 404"));

        mockMvc.perform(get("/v1/stores/404"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Resource not found"));
    }

    @Test
    void shouldRejectInvalidStoreId() throws Exception {
        mockMvc.perform(get("/v1/stores/-2"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bad Request"));
    }
}
