package com.foodrescue.app.shared.exception;

import java.util.Locale;

public class ConflictException extends RuntimeException {

    private final ErrorCode errorCode;

    public ConflictException(String message) {
        super(message);
        this.errorCode = resolveErrorCode(message);
    }

    public ConflictException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode != null ? errorCode : resolveErrorCode(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = resolveErrorCode(message);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    private static ErrorCode resolveErrorCode(String message) {
        if (message == null) {
            return ErrorCode.CONFLICT;
        }

        String normalized = message.toLowerCase(Locale.ROOT);
        if (normalized.contains("stock")) {
            return ErrorCode.INSUFFICIENT_STOCK;
        }
        if (normalized.contains("favorite")) {
            return ErrorCode.DUPLICATE_FAVORITE;
        }
        if (normalized.contains("reserve") && normalized.contains("expired")) {
            return ErrorCode.RESERVE_EXPIRED;
        }
        if (normalized.contains("payment") && normalized.contains("failed")) {
            return ErrorCode.PAYMENT_FAILED;
        }
        if (normalized.contains("not redeemable") || normalized.contains("redeemable")) {
            return ErrorCode.ORDER_NOT_REDEEMABLE;
        }
        if (normalized.contains("already cancelled")) {
            return ErrorCode.ORDER_ALREADY_CANCELLED;
        }
        if (normalized.contains("no-show") || normalized.contains("temporarily blocked")) {
            return ErrorCode.NO_SHOW_BLOCKED;
        }
        return ErrorCode.CONFLICT;
    }
}
