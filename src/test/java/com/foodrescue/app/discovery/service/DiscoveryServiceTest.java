package com.foodrescue.app.discovery.service;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import com.foodrescue.app.discovery.repository.DiscoveryRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiscoveryServiceTest {

    @Mock
    private DiscoveryRepository discoveryRepository;

    @InjectMocks
    private DiscoveryService discoveryService;

    @Test
    void shouldClampRadiusLimitOffsetAndNormalizeFilters() {
        when(discoveryRepository.findNearbyBags(
            anyDouble(),
            anyDouble(),
            anyInt(),
            anyInt(),
            anyInt(),
            nullable(String.class),
            nullable(String.class),
            nullable(BigDecimal.class)
        ))
            .thenReturn(List.of());

        discoveryService.findNearby(37.0, 35.3, 500000, 999, -10, " bakery ", " adana ", BigDecimal.valueOf(79.90));

        verify(discoveryRepository).findNearbyBags(
            37.0,
            35.3,
            200000,
            50,
            0,
            "BAKERY",
            "ADANA",
            BigDecimal.valueOf(79.90)
        );
    }

    @Test
    void shouldReturnRepositoryResults() {
        List<DiscoveryBagResponse> expected = List.of(
            new DiscoveryBagResponse(
                1L,
                2L,
                "Firindan Paket",
                "Sabah Ekmegi",
                "BAKERY",
                BigDecimal.valueOf(79.90),
                BigDecimal.valueOf(220.00),
                OffsetDateTime.parse("2026-04-06T23:00:00Z"),
                OffsetDateTime.parse("2026-04-06T18:00:00Z"),
                OffsetDateTime.parse("2026-04-06T21:00:00Z"),
                350.0,
                37.0,
                35.3
            )
        );

        when(discoveryRepository.findNearbyBags(37.0, 35.3, 5000, 20, 0, null, null, null)).thenReturn(expected);

        discoveryService.findNearby(37.0, 35.3, 5000, 20, 0, null, null, null);

        verify(discoveryRepository).findNearbyBags(37.0, 35.3, 5000, 20, 0, null, null, null);
    }

    @Test
    void shouldTreatBlankAndNonPositiveMaxPriceAsNoFilter() {
        when(discoveryRepository.findNearbyBags(
            anyDouble(),
            anyDouble(),
            anyInt(),
            anyInt(),
            anyInt(),
            nullable(String.class),
            nullable(String.class),
            nullable(BigDecimal.class)
        )).thenReturn(List.of());

        discoveryService.findNearby(37.0, 35.3, 5000, 20, 0, "  ", "", BigDecimal.ZERO);

        verify(discoveryRepository).findNearbyBags(37.0, 35.3, 5000, 20, 0, null, null, null);
    }
}
