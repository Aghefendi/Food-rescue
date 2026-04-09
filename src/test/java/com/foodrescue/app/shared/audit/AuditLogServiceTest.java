package com.foodrescue.app.shared.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    private AuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        auditLogService = new AuditLogService(auditLogRepository);
    }

    @Test
    void shouldWriteAuditEntry() {
        auditLogService.log(9L, "ADMIN_STORE_APPROVED", "STORE", "11", "127.0.0.1", "{\"merchantStatus\":\"ACTIVE\"}");

        verify(auditLogRepository).append(
            eq(9L),
            eq("ADMIN_STORE_APPROVED"),
            eq("STORE"),
            eq("11"),
            eq("127.0.0.1"),
            eq("{\"merchantStatus\":\"ACTIVE\"}"),
            org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void shouldBoundLimitForLatest() {
        when(auditLogRepository.findLatest(500)).thenReturn(List.of(
            new AuditLogEntry(
                1L,
                9L,
                "PAYMENT_INITIATED",
                "ORDER",
                "77",
                "127.0.0.1",
                null,
                OffsetDateTime.parse("2026-04-08T12:00:00Z")
            )
        ));

        List<AuditLogResponse> result = auditLogService.latest(1000);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).action()).isEqualTo("PAYMENT_INITIATED");
        verify(auditLogRepository).findLatest(500);
    }
}
