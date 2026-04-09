package com.foodrescue.app.discovery.repository;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import java.math.BigDecimal;
import java.util.List;

public interface DiscoveryRepository {

    List<DiscoveryBagResponse> findNearbyBags(
        double latitude,
        double longitude,
        int radiusMeters,
        int limit,
        int offset,
        String category,
        String city,
        BigDecimal maxSalePrice
    );
}
