package com.foodrescue.app.bags.service;

import com.foodrescue.app.bags.domain.BatchStatus;
import com.foodrescue.app.bags.domain.SurpriseBagBatch;
import com.foodrescue.app.bags.dto.BatchCreateRequest;
import com.foodrescue.app.bags.dto.BatchResponse;
import com.foodrescue.app.bags.dto.BatchUpdateRequest;
import com.foodrescue.app.bags.repository.SurpriseBagBatchRepository;
import com.foodrescue.app.notifications.service.NotificationDispatchService;
import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MerchantBatchService {

    private static final Logger log = LoggerFactory.getLogger(MerchantBatchService.class);

    private final SurpriseBagBatchRepository batchRepository;
    private final StoreRepository storeRepository;
    private final NotificationDispatchService notificationDispatchService;

    public MerchantBatchService(SurpriseBagBatchRepository batchRepository,
                                StoreRepository storeRepository,
                                NotificationDispatchService notificationDispatchService) {
        this.batchRepository = batchRepository;
        this.storeRepository = storeRepository;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Transactional
    public BatchResponse createBatch(BatchCreateRequest request) {
        Store store = storeRepository.findById(request.storeId())
            .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + request.storeId()));

        validateTemporalWindows(request.pickupStartAt(), request.pickupEndAt(), request.saleEndAt());

        SurpriseBagBatch batch = new SurpriseBagBatch();
        batch.setStore(store);
        batch.setTitle(request.title().trim());
        batch.setDescription(request.description());
        batch.setEstimatedRetailValue(request.estimatedRetailValue());
        batch.setSalePrice(request.salePrice());
        batch.setCurrency(request.currency().toUpperCase(Locale.ROOT));
        batch.setStockTotal(request.stockTotal());
        batch.setReservedQty(0);
        batch.setRedeemedQty(0);
        batch.setCancelledQty(0);
        batch.setPickupStartAt(request.pickupStartAt());
        batch.setPickupEndAt(request.pickupEndAt());
        batch.setSaleEndAt(request.saleEndAt());
        batch.setStatus(BatchStatus.DRAFT);
        batch.setFoodSafetyDisclaimer(request.foodSafetyDisclaimer().trim());
        batch.setAllergenNote(request.allergenNote());
        batch.setCreatedBy(request.createdBy());
        batch.setCreatedAt(OffsetDateTime.now());

        SurpriseBagBatch saved = batchRepository.save(batch);
        log.info("Batch created: batchId={}, storeId={}", saved.getId(), saved.getStore().getId());
        return toResponse(saved);
    }

    @Transactional
    public BatchResponse updateBatch(Long batchId, BatchUpdateRequest request) {
        SurpriseBagBatch batch = batchRepository.findById(batchId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));

        if (batch.getStatus() == BatchStatus.ARCHIVED) {
            throw new ConflictException("Archived batch cannot be updated");
        }

        validateTemporalWindows(request.pickupStartAt(), request.pickupEndAt(), request.saleEndAt());
        ensureStockNotBelowCommitted(request.stockTotal(), batch);

        batch.setTitle(request.title().trim());
        batch.setDescription(request.description());
        batch.setEstimatedRetailValue(request.estimatedRetailValue());
        batch.setSalePrice(request.salePrice());
        batch.setCurrency(request.currency().toUpperCase(Locale.ROOT));
        batch.setStockTotal(request.stockTotal());
        batch.setPickupStartAt(request.pickupStartAt());
        batch.setPickupEndAt(request.pickupEndAt());
        batch.setSaleEndAt(request.saleEndAt());
        batch.setFoodSafetyDisclaimer(request.foodSafetyDisclaimer().trim());
        batch.setAllergenNote(request.allergenNote());

        return toResponse(batchRepository.save(batch));
    }

    @Transactional
    public BatchResponse publishBatch(Long batchId) {
        SurpriseBagBatch batch = batchRepository.findById(batchId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));

        if (batch.getStore().getMerchantStatus() != StoreStatus.ACTIVE) {
            throw new ConflictException("Store must be ACTIVE to publish batch");
        }
        if (batch.getStockTotal() - batch.getReservedQty() - batch.getRedeemedQty() - batch.getCancelledQty() <= 0) {
            throw new ConflictException("Batch has no available stock to publish");
        }
        if (!batch.getSaleEndAt().isAfter(OffsetDateTime.now())) {
            throw new ConflictException("saleEndAt must be in the future before publish");
        }
        if (!batch.getPickupStartAt().isBefore(batch.getPickupEndAt())) {
            throw new ConflictException("pickupStartAt must be before pickupEndAt");
        }

        batch.setStatus(BatchStatus.PUBLISHED);
        SurpriseBagBatch saved = batchRepository.save(batch);
        log.info("Batch published: batchId={}, storeId={}", saved.getId(), saved.getStore().getId());
        try {
            notificationDispatchService.enqueueFavoriteStorePublishedNotifications(saved.getStore().getId(), saved.getId());
        } catch (Exception ex) {
            log.error("Failed to enqueue favorite-store notifications for batchId={}, storeId={}. "
                    + "Batch is published but followers were not notified.",
                    saved.getId(), saved.getStore().getId(), ex);
        }
        return toResponse(saved);
    }

    @Transactional
    public BatchResponse pauseBatch(Long batchId) {
        SurpriseBagBatch batch = batchRepository.findById(batchId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));

        if (batch.getStatus() != BatchStatus.PUBLISHED) {
            throw new ConflictException("Only PUBLISHED batch can be paused");
        }

        batch.setStatus(BatchStatus.PAUSED);
        log.info("Batch paused: batchId={}", batchId);
        return toResponse(batchRepository.save(batch));
    }

    @Transactional(readOnly = true)
    public List<BatchResponse> listStoreBatches(Long storeId) {
        if (!storeRepository.existsById(storeId)) {
            throw new ResourceNotFoundException("Store not found: " + storeId);
        }
        return batchRepository.findByStore_IdOrderByCreatedAtDesc(storeId).stream()
            .map(this::toResponse)
            .toList();
    }

    private void ensureStockNotBelowCommitted(int requestedStockTotal, SurpriseBagBatch batch) {
        int committed = batch.getReservedQty() + batch.getRedeemedQty() + batch.getCancelledQty();
        if (requestedStockTotal < committed) {
            throw new ConflictException("stockTotal cannot be lower than committed quantities");
        }
    }

    private void validateTemporalWindows(OffsetDateTime pickupStartAt, OffsetDateTime pickupEndAt, OffsetDateTime saleEndAt) {
        if (!pickupStartAt.isBefore(pickupEndAt)) {
            throw new ConflictException("pickupStartAt must be before pickupEndAt");
        }
        if (saleEndAt.isAfter(pickupStartAt)) {
            throw new ConflictException("saleEndAt must be before or equal to pickupStartAt");
        }
    }

    private BatchResponse toResponse(SurpriseBagBatch batch) {
        return new BatchResponse(
            batch.getId(),
            batch.getStore().getId(),
            batch.getStatus(),
            batch.getTitle(),
            batch.getDescription(),
            batch.getSalePrice(),
            batch.getEstimatedRetailValue(),
            batch.getCurrency(),
            batch.getStockTotal(),
            batch.getReservedQty(),
            batch.getRedeemedQty(),
            batch.getCancelledQty(),
            batch.getPickupStartAt(),
            batch.getPickupEndAt(),
            batch.getSaleEndAt(),
            batch.getFoodSafetyDisclaimer(),
            batch.getAllergenNote(),
            batch.getCreatedBy(),
            batch.getCreatedAt()
        );
    }
}
