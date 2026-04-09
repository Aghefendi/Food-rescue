package com.foodrescue.app.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResourceNotFoundExceptionTest {

    @Test
    void shouldInferStoreNotFoundCodeFromMessage() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Store not found: 11");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STORE_NOT_FOUND);
    }

    @Test
    void shouldInferBatchNotFoundCodeFromMessage() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Batch not found: 33");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.BATCH_NOT_FOUND);
    }

    @Test
    void shouldInferOrderNotFoundCodeFromMessage() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Order not found: 55");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    void shouldKeepExplicitErrorCodeWhenProvided() {
        ResourceNotFoundException ex = new ResourceNotFoundException(ErrorCode.STORE_NOT_FOUND, "Order not found: 10");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STORE_NOT_FOUND);
    }

    @Test
    void shouldReturnNullCodeWhenMessageIsUnknown() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Entity not found");

        assertThat(ex.getErrorCode()).isNull();
    }
}
