package com.foodrescue.app.discovery.service;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import com.foodrescue.app.discovery.repository.DiscoveryRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscoveryService {

    private static final int MIN_RADIUS_METERS = 100;
    private static final int MAX_RADIUS_METERS = 200_000;
    private static final int MAX_LIMIT = 50;

    private final DiscoveryRepository discoveryRepository;

    public DiscoveryService(DiscoveryRepository discoveryRepository) {
        this.discoveryRepository = discoveryRepository;
    }

    @Transactional(readOnly = true)
    public List<DiscoveryBagResponse> findNearby(
        double latitude,
        double longitude,
        int radiusMeters,
        int limit,
        int offset,
        String category,
        String city,
        BigDecimal maxSalePrice
    ) {
        int safeRadius = radiusMeters <= 0 ? 0 : clamp(radiusMeters, MIN_RADIUS_METERS, MAX_RADIUS_METERS);
        int safeLimit = clamp(limit, 1, MAX_LIMIT);
        int safeOffset = Math.max(offset, 0);
        String safeCategory = normalizeFilter(category);
        String safeCity = normalizeFilter(city);
        BigDecimal safeMaxSalePrice = maxSalePrice != null && maxSalePrice.signum() > 0 ? maxSalePrice : null;

        return discoveryRepository.findNearbyBags(
            latitude,
            longitude,
            safeRadius,
            safeLimit,
            safeOffset,
            safeCategory,
            safeCity,
            safeMaxSalePrice
        );
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private String normalizeFilter(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        normalized = normalized
            .replace("İ", "I")
            .replace("ı", "I")
            .replace("Ş", "S")
            .replace("ş", "S")
            .replace("Ğ", "G")
            .replace("ğ", "G")
            .replace("Ü", "U")
            .replace("ü", "U")
            .replace("Ö", "O")
            .replace("ö", "O")
            .replace("Ç", "C")
            .replace("ç", "C");
        return normalized.toUpperCase(Locale.ROOT);
    }
}
