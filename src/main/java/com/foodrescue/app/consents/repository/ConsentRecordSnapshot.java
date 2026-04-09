package com.foodrescue.app.consents.repository;

import java.time.OffsetDateTime;

public record ConsentRecordSnapshot(
    Long id,
    Long userId,
    String consentType,
    boolean granted,
    String legalTextVersion,
    OffsetDateTime grantedAt
) {
}
