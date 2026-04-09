package com.foodrescue.app.payments.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IyzicoSignatureServiceTest {

    private static final String SECRET = "test-iyzico-secret";

    private IyzicoSignatureService service;

    @BeforeEach
    void setUp() {
        service = new IyzicoSignatureService(SECRET);
    }

    // ------------------------------------------------------------------ happy path

    @Test
    void shouldSignAndVerifySuccessfully() {
        Long orderId = 100L;
        String idempotencyKey = "idem-001";
        String providerReference = "ref-abc";
        IyzicoCallbackStatus status = IyzicoCallbackStatus.SUCCESS;

        String signature = service.sign(orderId, idempotencyKey, providerReference, status);

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            orderId, idempotencyKey, providerReference, status, "{}", signature
        );

        assertThat(service.verify(command)).isTrue();
    }

    // ------------------------------------------------------------------ null / blank signature

    @Test
    void shouldRejectNullSignature() {
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", null
        );

        assertThat(service.verify(command)).isFalse();
    }

    @Test
    void shouldRejectBlankSignature() {
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", "   "
        );

        assertThat(service.verify(command)).isFalse();
    }

    // ------------------------------------------------------------------ wrong / tampered values

    @Test
    void shouldRejectWrongSignature() {
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", "deadbeef"
        );

        assertThat(service.verify(command)).isFalse();
    }

    @Test
    void shouldRejectTamperedOrderId() {
        String signature = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            2L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", signature
        );

        assertThat(service.verify(command)).isFalse();
    }

    @Test
    void shouldRejectTamperedStatus() {
        String signature = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.FAILED, "{}", signature
        );

        assertThat(service.verify(command)).isFalse();
    }

    // ------------------------------------------------------------------ provider reference edge cases

    @Test
    void shouldHandleNullProviderReference() {
        String signature = service.sign(1L, "idem-001", null, IyzicoCallbackStatus.SUCCESS);

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", null, IyzicoCallbackStatus.SUCCESS, "{}", signature
        );

        assertThat(service.verify(command)).isTrue();
    }

    @Test
    void shouldHandleWhitespaceInProviderReference() {
        // sign with whitespace-padded reference; normalize() should trim it
        String signature = service.sign(1L, "idem-001", "  ref-abc  ", IyzicoCallbackStatus.SUCCESS);

        // sign with already-trimmed reference should produce the same signature
        String signatureTrimmed = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);

        assertThat(signature).isEqualTo(signatureTrimmed);

        // verify with the trimmed reference and the whitespace-padded signature
        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", signature
        );

        assertThat(service.verify(command)).isTrue();
    }

    // ------------------------------------------------------------------ signature trimming

    @Test
    void shouldTrimSignatureBeforeVerify() {
        String signature = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);
        String paddedSignature = "  " + signature + "  ";

        ProcessPaymentCallbackCommand command = new ProcessPaymentCallbackCommand(
            1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS, "{}", paddedSignature
        );

        assertThat(service.verify(command)).isTrue();
    }

    // ------------------------------------------------------------------ determinism & secret isolation

    @Test
    void shouldProduceDeterministicSignature() {
        String first = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);
        String second = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void shouldProduceDifferentSignaturesForDifferentSecrets() {
        IyzicoSignatureService otherService = new IyzicoSignatureService("another-secret");

        String signatureA = service.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);
        String signatureB = otherService.sign(1L, "idem-001", "ref-abc", IyzicoCallbackStatus.SUCCESS);

        assertThat(signatureA).isNotEqualTo(signatureB);
    }
}
