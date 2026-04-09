package com.foodrescue.app.stores.controller;

import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/stores")
@Tag(name = "Stores", description = "Magaza detaylari (herkese acik)")
public class StoreController {

    private final StoreService storeService;

    public StoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @Operation(summary = "Magaza detayini getir")
    @SecurityRequirements
    @GetMapping("/{storeId}")
    public StoreDetailResponse getStoreDetail(@PathVariable @Positive Long storeId) {
        return storeService.getStoreDetail(storeId);
    }
}
