package com.foodrescue.app.stores.service;

import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.repository.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreService {

    private final StoreRepository storeRepository;

    public StoreService(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @Transactional(readOnly = true)
    public StoreDetailResponse getStoreDetail(Long storeId) {
        Store store = storeRepository.findById(storeId)
            .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + storeId));

        return new StoreDetailResponse(
            store.getId(),
            store.getDisplayName(),
            store.getCategory(),
            store.getPhone(),
            store.getAddressLine(),
            store.getDistrict(),
            store.getCity(),
            store.getMerchantStatus(),
            store.getPickupPolicyText()
        );
    }
}
