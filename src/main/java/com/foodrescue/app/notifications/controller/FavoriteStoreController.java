package com.foodrescue.app.notifications.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.foodrescue.app.notifications.dto.FavoriteStoreDetailResponse;
import com.foodrescue.app.notifications.dto.FavoriteStoreResponse;
import com.foodrescue.app.notifications.service.FavoriteStoreService;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorClaims;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/v1/favorites")
@Tag(name = "Favorites", description = "Favori magaza islemleri")
public class FavoriteStoreController {

    private final FavoriteStoreService favoriteStoreService;

    public FavoriteStoreController(FavoriteStoreService favoriteStoreService) {
        this.favoriteStoreService = favoriteStoreService;
    }

    @Operation(summary = "Favori magazalari listele")
    @GetMapping
    public List<FavoriteStoreDetailResponse> listFavoriteStores(
        @RequestParam(required = false) @Positive Long customerUserId
    ) {
        return favoriteStoreService.listFavoriteStores(resolveCustomerUserId(customerUserId));
    }

    @Operation(summary = "Magazayi favorilere ekle")
    @PostMapping("/{storeId}")
    public FavoriteStoreResponse addFavoriteStore(
        @PathVariable @Positive Long storeId,
        @RequestParam(required = false) @Positive Long customerUserId
    ) {
        return favoriteStoreService.addFavoriteStore(resolveCustomerUserId(customerUserId), storeId);
    }

    @Operation(summary = "Magazayi favorilerden cikar")
    @DeleteMapping("/{storeId}")
    public FavoriteStoreResponse removeFavoriteStore(
        @PathVariable @Positive Long storeId,
        @RequestParam(required = false) @Positive Long customerUserId
    ) {
        return favoriteStoreService.removeFavoriteStore(resolveCustomerUserId(customerUserId), storeId);
    }

    private Long resolveCustomerUserId(Long requestedCustomerUserId) {
        Long customerUserId = ActorClaims.resolveValidatedActorUserId(
            SecurityContextHolder.getContext().getAuthentication(),
            requestedCustomerUserId,
            "customerUserId"
        );
        if (customerUserId == null) {
            throw new UnauthorizedException("Missing customerUserId");
        }

        return customerUserId;
    }
}
