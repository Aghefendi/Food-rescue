package com.foodrescue.app.stores.service;

import com.foodrescue.app.shared.exception.ConflictException;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.stores.domain.MerchantMember;
import com.foodrescue.app.stores.domain.MerchantMemberRole;
import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StorePickupSlot;
import com.foodrescue.app.stores.domain.StoreStatus;
import com.foodrescue.app.stores.dto.MerchantOnboardingResponse;
import com.foodrescue.app.stores.dto.MerchantStoreOnboardingRequest;
import com.foodrescue.app.stores.dto.MerchantStoreUpdateRequest;
import com.foodrescue.app.stores.dto.PickupSlotRequest;
import com.foodrescue.app.stores.dto.PickupSlotResponse;
import com.foodrescue.app.stores.dto.PickupSlotsUpdateRequest;
import com.foodrescue.app.stores.dto.StoreDetailResponse;
import com.foodrescue.app.stores.repository.MerchantMemberRepository;
import com.foodrescue.app.stores.repository.StorePickupSlotRepository;
import com.foodrescue.app.stores.repository.StoreRepository;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.locationtech.jts.geom.Point;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MerchantStoreService {

    private static final Logger log = LoggerFactory.getLogger(MerchantStoreService.class);

    private final StoreRepository storeRepository;
    private final MerchantMemberRepository merchantMemberRepository;
    private final StorePickupSlotRepository storePickupSlotRepository;
    private final TurkeyGeocodingService geocodingService;

    public MerchantStoreService(
        StoreRepository storeRepository,
        MerchantMemberRepository merchantMemberRepository,
        StorePickupSlotRepository storePickupSlotRepository,
        TurkeyGeocodingService geocodingService
    ) {
        this.storeRepository = storeRepository;
        this.merchantMemberRepository = merchantMemberRepository;
        this.storePickupSlotRepository = storePickupSlotRepository;
        this.geocodingService = geocodingService;
    }

    @Transactional
    public MerchantOnboardingResponse onboard(MerchantStoreOnboardingRequest request) {
        List<MerchantMember> existingMemberships = merchantMemberRepository.findByUserId(request.merchantUserId());
        if (!existingMemberships.isEmpty()) {
            List<Long> storeIds = existingMemberships.stream()
                .map(MerchantMember::getStoreId)
                .toList();
            List<Store> existingStores = storeRepository.findAllById(storeIds);
            for (Store existingStore : existingStores) {
                StoreStatus status = existingStore.getMerchantStatus();
                if (status == StoreStatus.PENDING_APPROVAL || status == StoreStatus.ACTIVE) {
                    throw new ConflictException("Active store application already exists");
                }
            }
        }

        Store store = new Store();
        store.setLegalName(request.legalName());
        store.setDisplayName(request.displayName());
        store.setCategory(request.category());
        store.setPhone(request.phone());
        store.setAddressLine(request.addressLine());
        store.setDistrict(request.district());
        store.setCity(request.city());
        store.setPickupPolicyText(request.pickupPolicyText());
        store.setMerchantStatus(StoreStatus.PENDING_APPROVAL);

        // Auto-geocode from city/district
        Point location = geocodingService.resolveLocation(request.city(), request.district());
        if (location != null) {
            store.setLocation(location);
            log.info("Auto-geocoded store location for city='{}', district='{}'", request.city(), request.district());
        }

        OffsetDateTime now = OffsetDateTime.now();
        store.setCreatedAt(now);
        store.setUpdatedAt(now);
        Store savedStore = storeRepository.save(store);

        MerchantMember ownerMembership = new MerchantMember();
        ownerMembership.setStoreId(savedStore.getId());
        ownerMembership.setUserId(request.merchantUserId());
        ownerMembership.setRole(MerchantMemberRole.OWNER);
        ownerMembership.setCreatedAt(OffsetDateTime.now());
        merchantMemberRepository.save(ownerMembership);

        if (request.pickupSlots() != null && !request.pickupSlots().isEmpty()) {
            replacePickupSlots(savedStore.getId(), new PickupSlotsUpdateRequest(request.pickupSlots()));
        }

        return new MerchantOnboardingResponse(savedStore.getId(), savedStore.getMerchantStatus(), "Store onboarding created");
    }

    @Transactional(readOnly = true)
    public List<StoreDetailResponse> listMyStores(Long merchantUserId) {
        List<MerchantMember> memberships = merchantMemberRepository.findByUserId(merchantUserId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        List<Long> storeIds = memberships.stream()
            .map(MerchantMember::getStoreId)
            .toList();
        return storeRepository.findAllById(storeIds).stream()
            .map(store -> new StoreDetailResponse(
                store.getId(),
                store.getDisplayName(),
                store.getCategory(),
                store.getPhone(),
                store.getAddressLine(),
                store.getDistrict(),
                store.getCity(),
                store.getMerchantStatus(),
                store.getPickupPolicyText()
            ))
            .toList();
    }

    @Transactional
    public StoreDetailResponse updateStore(Long storeId, MerchantStoreUpdateRequest request) {
        Store store = storeRepository.findById(storeId)
            .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + storeId));

        // Re-geocode if city or district changed
        boolean cityChanged = !request.city().equals(store.getCity());
        boolean districtChanged = !request.district().equals(store.getDistrict());

        store.setPhone(request.phone());
        store.setAddressLine(request.addressLine());
        store.setDistrict(request.district());
        store.setCity(request.city());
        store.setPickupPolicyText(request.pickupPolicyText());

        if (cityChanged || districtChanged) {
            Point newLocation = geocodingService.resolveLocation(request.city(), request.district());
            if (newLocation != null) {
                store.setLocation(newLocation);
                log.info("Re-geocoded store {} location for city='{}', district='{}'",
                    storeId, request.city(), request.district());
            }
        }

        store.setUpdatedAt(OffsetDateTime.now());
        Store updated = storeRepository.save(store);

        return new StoreDetailResponse(
            updated.getId(),
            updated.getDisplayName(),
            updated.getCategory(),
            updated.getPhone(),
            updated.getAddressLine(),
            updated.getDistrict(),
            updated.getCity(),
            updated.getMerchantStatus(),
            updated.getPickupPolicyText()
        );
    }

    @Transactional
    public List<PickupSlotResponse> replacePickupSlots(Long storeId, PickupSlotsUpdateRequest request) {
        ensureStoreExists(storeId);
        validatePickupSlots(request.slots());

        storePickupSlotRepository.deleteByStoreId(storeId);
        List<StorePickupSlot> slotsToSave = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();

        for (PickupSlotRequest slotRequest : request.slots()) {
            StorePickupSlot slot = new StorePickupSlot();
            slot.setStoreId(storeId);
            slot.setDayOfWeek(slotRequest.dayOfWeek());
            slot.setStartTime(LocalTime.parse(slotRequest.startTime()));
            slot.setEndTime(LocalTime.parse(slotRequest.endTime()));
            slot.setActive(true);
            slot.setCreatedAt(now);
            slot.setUpdatedAt(now);
            slotsToSave.add(slot);
        }

        List<StorePickupSlot> saved = storePickupSlotRepository.saveAll(slotsToSave);
        return saved.stream()
            .map(this::toPickupSlotResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PickupSlotResponse> getPickupSlots(Long storeId) {
        ensureStoreExists(storeId);
        return storePickupSlotRepository.findByStoreIdOrderByDayOfWeekAscStartTimeAsc(storeId).stream()
            .map(this::toPickupSlotResponse)
            .toList();
    }

    private void ensureStoreExists(Long storeId) {
        if (!storeRepository.existsById(storeId)) {
            throw new ResourceNotFoundException("Store not found: " + storeId);
        }
    }

    private PickupSlotResponse toPickupSlotResponse(StorePickupSlot slot) {
        return new PickupSlotResponse(
            slot.getId(),
            slot.getDayOfWeek(),
            slot.getStartTime().toString(),
            slot.getEndTime().toString()
        );
    }

    private void validatePickupSlots(List<PickupSlotRequest> slots) {
        Map<java.time.DayOfWeek, List<TimeWindow>> groupedWindows = new HashMap<>();

        for (PickupSlotRequest slot : slots) {
            LocalTime start = LocalTime.parse(slot.startTime());
            LocalTime end = LocalTime.parse(slot.endTime());
            if (!start.isBefore(end)) {
                throw new ConflictException("Pickup slot start time must be before end time");
            }

            groupedWindows.computeIfAbsent(slot.dayOfWeek(), ignored -> new ArrayList<>())
                .add(new TimeWindow(start, end));
        }

        for (Map.Entry<java.time.DayOfWeek, List<TimeWindow>> entry : groupedWindows.entrySet()) {
            List<TimeWindow> windows = entry.getValue();
            windows.sort(Comparator.comparing(TimeWindow::start));
            for (int i = 1; i < windows.size(); i++) {
                TimeWindow previous = windows.get(i - 1);
                TimeWindow current = windows.get(i);
                if (current.start().isBefore(previous.end()) || current.start().equals(previous.start())) {
                    throw new ConflictException("Duplicate or overlapping pickup slot detected for " + entry.getKey());
                }
            }
        }
    }

    private record TimeWindow(LocalTime start, LocalTime end) {
    }
}
