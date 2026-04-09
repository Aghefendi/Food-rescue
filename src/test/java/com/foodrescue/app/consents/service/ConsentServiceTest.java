package com.foodrescue.app.consents.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.foodrescue.app.consents.dto.ConsentRecordResponse;
import com.foodrescue.app.consents.dto.RecordConsentRequest;
import com.foodrescue.app.consents.repository.ConsentRecordSnapshot;
import com.foodrescue.app.consents.repository.ConsentRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConsentServiceTest {

    @Mock
    private ConsentRepository consentRepository;

    private ConsentService consentService;

    @BeforeEach
    void setUp() {
        consentService = new ConsentService(consentRepository);
    }

    @Test
    void shouldRecordConsent() {
        when(consentRepository.save(eq(101L), eq("KVKK"), eq(true), eq("v1.0"), any()))
            .thenReturn(new ConsentRecordSnapshot(
                1L,
                101L,
                "KVKK",
                true,
                "v1.0",
                OffsetDateTime.parse("2026-04-07T09:00:00Z")
            ));

        ConsentRecordResponse response = consentService.recordConsent(new RecordConsentRequest(
            101L,
            "KVKK",
            true,
            "v1.0"
        ));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(101L);
        assertThat(response.consentType()).isEqualTo("KVKK");
        assertThat(response.granted()).isTrue();
    }

    @Test
    void shouldListConsentHistory() {
        when(consentRepository.findByUserId(101L)).thenReturn(List.of(
            new ConsentRecordSnapshot(
                2L,
                101L,
                "MARKETING_SMS",
                false,
                "v2.1",
                OffsetDateTime.parse("2026-04-08T10:00:00Z")
            )
        ));

        List<ConsentRecordResponse> history = consentService.listConsents(101L);

        assertThat(history).hasSize(1);
        assertThat(history.get(0).consentType()).isEqualTo("MARKETING_SMS");
        assertThat(history.get(0).granted()).isFalse();
    }
}
