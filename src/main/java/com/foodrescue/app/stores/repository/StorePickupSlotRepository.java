package com.foodrescue.app.stores.repository;

import com.foodrescue.app.stores.domain.StorePickupSlot;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StorePickupSlotRepository extends JpaRepository<StorePickupSlot, Long> {

    List<StorePickupSlot> findByStoreIdOrderByDayOfWeekAscStartTimeAsc(Long storeId);

    void deleteByStoreId(Long storeId);
}
