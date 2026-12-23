package com.kuraliupdates.bazaar.dto.seller;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SellerDiscountRequest(
        @Schema(description = "Minimum bill amount to qualify", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", example = "500.00") @NotNull @DecimalMin("0") BigDecimal minBillAmount,
        @Schema(description = "Percentage discount", minimum = "0", example = "10.00") @DecimalMin("0") BigDecimal discountPercentage,
        @Schema(description = "Flat discount amount", minimum = "0", example = "50.00") @DecimalMin("0") BigDecimal flatDiscount,
        @Schema(description = "Discount description", requiredMode = Schema.RequiredMode.REQUIRED, example = "Weekend savings") @NotBlank String description
) {}