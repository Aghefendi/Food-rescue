package com.foodrescue.app.consents.repository;

import java.time.OffsetDateTime;
import java.util.List;

public interface ConsentRepository {

    ConsentRecordSnapshot save(Long userId,
                               String consentType,
                               boolean granted,
                               String legalTextVersion,
                               OffsetDateTime grantedAt);

    List<ConsentRecordSnapshot> findByUserId(Long userId);
}
