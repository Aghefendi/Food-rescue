package com.foodrescue.app.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ConflictExceptionTest {

    @Test
    void shouldInferInsufficientStockCode() {
        ConflictException ex = new ConflictException("Stock cannot be reserved");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_STOCK);
    }

    @Test
    void shouldInferDuplicateFavoriteCode() {
        ConflictException ex = new ConflictException("Favorite already exists");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE_FAVORITE);
    }

    @Test
    void shouldInferOrderNotRedeemableCode() {
        ConflictException ex = new ConflictException("Order is not redeemable in status: EXPIRED");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_REDEEMABLE);
    }

    @Test
    void shouldInferNoShowBlockedCode() {
        ConflictException ex = new ConflictException("Customer is temporarily blocked due to repeated no-show events");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NO_SHOW_BLOCKED);
    }

    @Test
    void shouldFallbackToGenericConflictCode() {
        ConflictException ex = new ConflictException("Generic conflict happened");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void shouldKeepExplicitErrorCodeWhenProvided() {
        ConflictException ex = new ConflictException(ErrorCode.PAYMENT_FAILED, "Stock issue");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_FAILED);
    }
}
