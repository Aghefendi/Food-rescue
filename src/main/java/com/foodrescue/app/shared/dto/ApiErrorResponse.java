package com.foodrescue.app.shared.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Standard error response (RFC 7807)")
public record ApiErrorResponse(
    OffsetDateTime timestamp,
    @Schema(example = "400") int status,
    @Schema(example = "Bad Request") String error,
    @Schema(example = "Validation failed") String message,
    @Schema(example = "/v1/orders/reserve") String path,
    @Schema(description = "Field-level validation errors") List<String> details
) {
}
