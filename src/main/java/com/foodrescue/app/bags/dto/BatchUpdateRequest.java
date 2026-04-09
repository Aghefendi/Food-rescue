package com.foodrescue.app.bags.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Update an existing surprise bag batch")
public record BatchUpdateRequest(
    @Schema(example = "Aksamustu Paketi v2") @NotBlank String title,
    @Schema(example = "Guncelenmis icerik") String description,
    @Schema(example = "90.00") @NotNull @DecimalMin(value = "0.01") BigDecimal estimatedRetailValue,
    @Schema(example = "34.90") @NotNull @DecimalMin(value = "0.01") BigDecimal salePrice,
    @Schema(example = "TRY") @NotBlank @Size(min = 3, max = 3) String currency,
    @Schema(example = "15") @Min(1) int stockTotal,
    @NotNull @FutureOrPresent OffsetDateTime pickupStartAt,
    @NotNull @FutureOrPresent OffsetDateTime pickupEndAt,
    @NotNull @FutureOrPresent OffsetDateTime saleEndAt,
    @NotBlank String foodSafetyDisclaimer,
    String allergenNote
) {
}
