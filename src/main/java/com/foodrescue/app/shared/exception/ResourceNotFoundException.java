package com.foodrescue.app.shared.exception;

import java.util.Locale;

public class ResourceNotFoundException extends RuntimeException {

    private final ErrorCode errorCode;

    public ResourceNotFoundException(String message) {
        super(message);
        this.errorCode = resolveErrorCode(message);
    }

    public ResourceNotFoundException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode != null ? errorCode : resolveErrorCode(message);
    }

    public ResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = resolveErrorCode(message);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    private static ErrorCode resolveErrorCode(String message) {
        if (message == null) {
            return null;
        }

        String normalized = message.toLowerCase(Locale.ROOT);
        if (normalized.contains("store")) {
            return ErrorCode.STORE_NOT_FOUND;
        }
        if (normalized.contains("batch")) {
            return ErrorCode.BATCH_NOT_FOUND;
        }
        if (normalized.contains("order")) {
            return ErrorCode.ORDER_NOT_FOUND;
        }
        return null;
    }
}
