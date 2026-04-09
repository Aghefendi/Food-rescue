package com.foodrescue.app.notifications.service;

import com.foodrescue.app.notifications.dto.FavoriteStoreDetailResponse;
import com.foodrescue.app.notifications.dto.FavoriteStoreResponse;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import com.foodrescue.app.shared.exception.ErrorCode;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteStoreService {

    private final NotificationRepository notificationRepository;

    public FavoriteStoreService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<FavoriteStoreDetailResponse> listFavoriteStores(Long customerUserId) {
        return notificationRepository.findFavoriteStores(customerUserId).stream()
            .map(v -> new FavoriteStoreDetailResponse(
                v.storeId(), v.displayName(), v.category(),
                v.city(), v.district(), v.createdAt()))
            .toList();
    }

    @Transactional
    public FavoriteStoreResponse addFavoriteStore(Long customerUserId, Long storeId) {
        ensureStoreExists(storeId);
        notificationRepository.addFavoriteStore(customerUserId, storeId);
        return new FavoriteStoreResponse(customerUserId, storeId, true);
    }

    @Transactional
    public FavoriteStoreResponse removeFavoriteStore(Long customerUserId, Long storeId) {
        ensureStoreExists(storeId);
        notificationRepository.removeFavoriteStore(customerUserId, storeId);
        return new FavoriteStoreResponse(customerUserId, storeId, false);
    }

    private void ensureStoreExists(Long storeId) {
        if (!notificationRepository.storeExists(storeId)) {
            throw new ResourceNotFoundException(ErrorCode.STORE_NOT_FOUND, "Store not found: " + storeId);
        }
    }
}
