package com.foodrescue.app.bags.repository;

import com.foodrescue.app.bags.domain.SurpriseBagBatch;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SurpriseBagBatchRepository extends JpaRepository<SurpriseBagBatch, Long> {

    @EntityGraph(attributePaths = "store")
    List<SurpriseBagBatch> findByStore_IdOrderByCreatedAtDesc(Long storeId);
}
