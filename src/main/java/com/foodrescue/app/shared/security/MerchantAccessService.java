package com.foodrescue.app.shared.security;

import com.foodrescue.app.bags.domain.SurpriseBagBatch;
import com.foodrescue.app.bags.repository.SurpriseBagBatchRepository;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import org.springframework.stereotype.Service;

@Service
public class MerchantAccessService {

    private final MerchantMemberRepository merchantMemberRepository;
    private final SurpriseBagBatchRepository surpriseBagBatchRepository;

    public MerchantAccessService(
        MerchantMemberRepository merchantMemberRepository,
        SurpriseBagBatchRepository surpriseBagBatchRepository
    ) {
        this.merchantMemberRepository = merchantMemberRepository;
        this.surpriseBagBatchRepository = surpriseBagBatchRepository;
    }

    public void assertStoreAccess(Long actorUserId, Long storeId) {
        if (!merchantMemberRepository.existsByStoreIdAndUserId(storeId, actorUserId)) {
            throw new UnauthorizedException("Actor is not a member of store: " + storeId);
        }
    }

    public void assertBatchAccess(Long actorUserId, Long batchId) {
        SurpriseBagBatch batch = surpriseBagBatchRepository.findById(batchId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));

        assertStoreAccess(actorUserId, batch.getStore().getId());
    }
}
