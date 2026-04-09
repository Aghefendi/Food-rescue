package com.foodrescue.app.stores.repository;

import com.foodrescue.app.stores.domain.MerchantMember;
import com.foodrescue.app.stores.domain.MerchantMemberRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantMemberRepository extends JpaRepository<MerchantMember, Long> {

    List<MerchantMember> findByUserId(Long userId);

    boolean existsByStoreIdAndUserId(Long storeId, Long userId);

    Optional<MerchantMember> findByStoreIdAndRole(Long storeId, MerchantMemberRole role);
}
