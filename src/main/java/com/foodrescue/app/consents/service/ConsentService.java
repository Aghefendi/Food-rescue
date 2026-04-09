package com.foodrescue.app.consents.service;

import com.foodrescue.app.consents.dto.ConsentRecordResponse;
import com.foodrescue.app.consents.dto.RecordConsentRequest;
import com.foodrescue.app.consents.repository.ConsentRecordSnapshot;
import com.foodrescue.app.consents.repository.ConsentRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsentService {

    private final ConsentRepository consentRepository;

    public ConsentService(ConsentRepository consentRepository) {
        this.consentRepository = consentRepository;
    }

    @Transactional
    public ConsentRecordResponse recordConsent(RecordConsentRequest request) {
        ConsentRecordSnapshot snapshot = consentRepository.save(
            request.userId(),
            request.consentType().trim(),
            request.granted(),
            request.legalTextVersion().trim(),
            OffsetDateTime.now()
        );

        return toResponse(snapshot);
    }

    @Transactional(readOnly = true)
    public List<ConsentRecordResponse> listConsents(Long userId) {
        return consentRepository.findByUserId(userId).stream()
            .map(this::toResponse)
            .toList();
    }

    private ConsentRecordResponse toResponse(ConsentRecordSnapshot snapshot) {
        return new ConsentRecordResponse(
            snapshot.id(),
            snapshot.userId(),
            snapshot.consentType(),
            snapshot.granted(),
            snapshot.legalTextVersion(),
            snapshot.grantedAt()
        );
    }
}
