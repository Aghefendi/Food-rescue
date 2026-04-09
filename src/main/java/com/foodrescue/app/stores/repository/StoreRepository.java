package com.foodrescue.app.stores.repository;

import com.foodrescue.app.stores.domain.Store;
import com.foodrescue.app.stores.domain.StoreStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreRepository extends JpaRepository<Store, Long> {

	List<Store> findByMerchantStatusOrderByCreatedAtAsc(StoreStatus merchantStatus);
}
