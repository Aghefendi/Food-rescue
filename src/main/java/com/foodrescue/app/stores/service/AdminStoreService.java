package com.foodrescue.app.stores.service;

import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.security.ActorRole;
import com.foodrescue.app.stores.domain.MerchantMemberRole;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.AdminApproveStoreResponse;
import com.foodrescue.app.stores.dto.AdminRejectStoreRequest;
import com.foodrescue.app.stores.dto.AdminRejectStoreResponse;
import com.foodrescue.app.stores.dto.MerchantApplicationResponse;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminStoreService {

    private static final Logger log = LoggerFactory.getLogger(AdminStoreService.class);

    private final StoreRepository storeRepository;
    private final MerchantMemberRepository merchantMemberRepository;
    private final UserRepository userRepository;

    public AdminStoreService(
        StoreRepository storeRepository,
        MerchantMemberRepository merchantMemberRepository,
        UserRepository userRepository
    ) {
        this.storeRepository = storeRepository;
        this.merchantMemberRepository = merchantMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<MerchantApplicationResponse> getPendingApplications() {
        return storeRepository.findByMerchantStatusOrderByCreatedAtAsc(StoreStatus.PENDING_APPROVAL).stream()
            .map(store -> new MerchantApplicationResponse(
                store.getId(),
                store.getDisplayName(),
                store.getCity(),
                store.getDistrict(),
                store.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public AdminApproveStoreResponse approveStore(Long storeId) {
        Store store = storeRepository.findById(storeId)
            .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + storeId));

        if (store.getMerchantStatus() != StoreStatus.PENDING_APPROVAL) {
            throw new ConflictException("Store must be in PENDING_APPROVAL status to approve. Current: " + store.getMerchantStatus());
        }

        OffsetDateTime now = OffsetDateTime.now();
        store.setMerchantStatus(StoreStatus.ACTIVE);
        store.setRejectionReason(null);
        store.setApprovedAt(now);
        store.setRejectedAt(null);
        store.setUpdatedAt(now);
        Store approved = storeRepository.save(store);

        upgradeOwnerToMerchant(storeId);

        log.info("ADMIN_STORE_APPROVED: storeId={}, storeName={}", storeId, store.getDisplayName());

        return new AdminApproveStoreResponse(
            approved.getId(),
            approved.getMerchantStatus(),
            approved.getApprovedAt()
        );
    }

    private void upgradeOwnerToMerchant(Long storeId) {
        merchantMemberRepository.findByStoreIdAndRole(storeId, MerchantMemberRole.OWNER)
            .ifPresent(owner -> {
                userRepository.findById(owner.getUserId()).ifPresent(user -> {
                    if (!ActorRole.MERCHANT.name().equals(user.getRole())) {
                        log.info("Upgrading user {} role from {} to MERCHANT (store {} approved)",
                            user.getId(), user.getRole(), storeId);
                        user.setRole(ActorRole.MERCHANT.name());
                        userRepository.save(user);
                    }
                });
            });
    }

    @Transactional
    public AdminRejectStoreResponse rejectStore(Long storeId, AdminRejectStoreRequest request) {
        Store store = storeRepository.findById(storeId)
            .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + storeId));

        if (store.getMerchantStatus() != StoreStatus.PENDING_APPROVAL) {
            throw new ConflictException("Store must be in PENDING_APPROVAL status to reject. Current: " + store.getMerchantStatus());
        }

        OffsetDateTime now = OffsetDateTime.now();
        store.setMerchantStatus(StoreStatus.REJECTED);
        store.setRejectionReason(request.reason());
        store.setRejectedAt(now);
        store.setUpdatedAt(now);
        Store rejected = storeRepository.save(store);

        log.info("ADMIN_STORE_REJECTED: storeId={}, storeName={}, reason={}", storeId, store.getDisplayName(), request.reason());

        return new AdminRejectStoreResponse(
            rejected.getId(),
            rejected.getMerchantStatus(),
            rejected.getRejectionReason(),
            rejected.getRejectedAt()
        );
    }
}
