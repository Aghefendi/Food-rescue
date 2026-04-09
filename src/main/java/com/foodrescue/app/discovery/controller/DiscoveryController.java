package com.foodrescue.app.discovery.controller;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import com.foodrescue.app.discovery.service.DiscoveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/bags")
@Tag(name = "Discovery", description = "Yakinlardaki surpriz paketleri kesfet")
public class DiscoveryController {

    private final DiscoveryService discoveryService;

    public DiscoveryController(DiscoveryService discoveryService) {
        this.discoveryService = discoveryService;
    }

    @Operation(summary = "Yakinlardaki paketleri listele (PostGIS)")
    @SecurityRequirements
    @GetMapping("/nearby")
    public List<DiscoveryBagResponse> nearby(
        @RequestParam(value = "lat", defaultValue = "0") @DecimalMin(value = "-90.0") @DecimalMax(value = "90.0") double lat,
        @RequestParam(value = "lng", defaultValue = "0") @DecimalMin(value = "-180.0") @DecimalMax(value = "180.0") double lng,
        @RequestParam(value = "radiusMeters", defaultValue = "0") @Min(0) @Max(200000) int radiusMeters,
        @RequestParam(value = "limit", defaultValue = "20") @Min(1) @Max(50) int limit,
        @RequestParam(value = "offset", defaultValue = "0") @Min(0) int offset,
        @RequestParam(value = "category", required = false) String category,
        @RequestParam(value = "city", required = false) String city,
        @RequestParam(value = "maxSalePrice", required = false) @DecimalMin(value = "0.01") BigDecimal maxSalePrice
    ) {
        return discoveryService.findNearby(lat, lng, radiusMeters, limit, offset, category, city, maxSalePrice);
    }
}
