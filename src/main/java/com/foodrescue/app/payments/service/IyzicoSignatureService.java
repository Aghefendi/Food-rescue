package com.foodrescue.app.payments.service;

import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class IyzicoSignatureService {

    private final String signatureSecret;

    public IyzicoSignatureService(
        @Value("${payments.iyzico.signature-secret}") String signatureSecret
    ) {
        this.signatureSecret = signatureSecret;
    }

    public boolean verify(ProcessPaymentCallbackCommand command) {
        if (command.signature() == null || command.signature().isBlank()) {
            return false;
        }
        String expected = sign(
            command.orderId(),
            command.idempotencyKey(),
            command.providerReference(),
            command.status()
        );
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = command.signature().trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }

    public String sign(Long orderId, String idempotencyKey, String providerReference, IyzicoCallbackStatus status) {
        String payload = orderId + "|" + idempotencyKey + "|" + normalize(providerReference) + "|" + status.name();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signatureSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to calculate iyzico callback signature", ex);
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
