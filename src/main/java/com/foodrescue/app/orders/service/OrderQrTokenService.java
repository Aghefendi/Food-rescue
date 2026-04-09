package com.foodrescue.app.orders.service;

import com.foodrescue.app.shared.exception.ConflictException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class OrderQrTokenService {

    private final String signatureSecret;

    public OrderQrTokenService(
        @Value("${orders.redeem.qr-signature-secret}") String signatureSecret
    ) {
        this.signatureSecret = signatureSecret;
    }

    public String generateToken(Long orderId, String pickupCode) {
        String payload = orderId + "|" + pickupCode;
        String encodedPayload = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encodedPayload + "." + sign(payload);
    }

    public OrderQrTokenPayload parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            throw new ConflictException("Pickup QR token is required");
        }

        String[] parts = token.trim().split("\\.");
        if (parts.length != 2) {
            throw new ConflictException("Invalid pickup QR token format");
        }

        String payload = decodePayload(parts[0]);
        String expectedSignature = sign(payload);
        if (!MessageDigest.isEqual(
            expectedSignature.getBytes(StandardCharsets.UTF_8),
            parts[1].getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ConflictException("Invalid pickup QR token signature");
        }

        String[] payloadParts = payload.split("\\|");
        if (payloadParts.length != 2) {
            throw new ConflictException("Invalid pickup QR token payload");
        }

        try {
            Long orderId = Long.parseLong(payloadParts[0]);
            String pickupCode = payloadParts[1];
            if (pickupCode.isBlank()) {
                throw new ConflictException("Invalid pickup QR token payload");
            }
            return new OrderQrTokenPayload(orderId, pickupCode);
        } catch (NumberFormatException ex) {
            throw new ConflictException("Invalid pickup QR token payload");
        }
    }

    private String decodePayload(String encodedPayload) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(encodedPayload);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new ConflictException("Invalid pickup QR token payload");
        }
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signatureSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to sign pickup QR token", ex);
        }
    }
}
