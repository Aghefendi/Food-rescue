package com.foodrescue.app.bags.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Create a new surprise bag batch")
public record BatchCreateRequest(
    @Schema(example = "5") @NotNull @Positive Long storeId,
    @Schema(example = "Aksamustu Paketi") @NotBlank String title,
    @Schema(example = "Gunun kalan lezzetleri") String description,
    @Schema(description = "Original retail value", example = "80.00") @NotNull @DecimalMin(value = "0.01") BigDecimal estimatedRetailValue,
    @Schema(description = "Discounted sale price", example = "29.90") @NotNull @DecimalMin(value = "0.01") BigDecimal salePrice,
    @Schema(description = "ISO 4217 currency code", example = "TRY") @NotBlank @Size(min = 3, max = 3) String currency,
    @Schema(description = "Total bags available", example = "10") @Min(1) int stockTotal,
    @Schema(description = "Pickup window start") @NotNull @FutureOrPresent OffsetDateTime pickupStartAt,
    @Schema(description = "Pickup window end") @NotNull @FutureOrPresent OffsetDateTime pickupEndAt,
    @Schema(description = "Listing visible until") @NotNull @FutureOrPresent OffsetDateTime saleEndAt,
    @Schema(example = "Allerjen bilgisi icin magazaya danisabilirsiniz") @NotBlank String foodSafetyDisclaimer,
    @Schema(example = "Gluten, sut urunleri icerebilir") String allergenNote,
    @Schema(description = "Merchant user ID creating the batch", example = "7") @NotNull @Positive Long createdBy
) {
}
