package com.foodrescue.app.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodrescue.app.shared.exception.ConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderQrTokenServiceTest {

    private OrderQrTokenService orderQrTokenService;

    @BeforeEach
    void setUp() {
        orderQrTokenService = new OrderQrTokenService("test-qr-secret");
    }

    @Test
    void shouldGenerateAndParseQrToken() {
        String token = orderQrTokenService.generateToken(7001L, "123456");

        OrderQrTokenPayload payload = orderQrTokenService.parseAndVerify(token);

        assertThat(payload.orderId()).isEqualTo(7001L);
        assertThat(payload.pickupCode()).isEqualTo("123456");
    }

    @Test
    void shouldRejectTokenWithInvalidSignature() {
        String token = orderQrTokenService.generateToken(7001L, "123456");
        String tampered = token.substring(0, token.length() - 1) + "0";

        assertThatThrownBy(() -> orderQrTokenService.parseAndVerify(tampered))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup QR token signature");
    }

    @Test
    void shouldRejectMalformedToken() {
        assertThatThrownBy(() -> orderQrTokenService.parseAndVerify("not-a-token"))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Invalid pickup QR token format");
    }
}
