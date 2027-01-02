package com.kuraliupdates.bazaar.dto.seller;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record SellerProductRequest(
        @Schema(description = "Product title (trimmed)", maxLength = 255, requiredMode = Schema.RequiredMode.REQUIRED, example = "Premium basmati rice") @NotBlank String title,
        @Schema(description = "Product category (trimmed)", maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED, example = "Grocery") @NotBlank String category,
        @Schema(description = "Product description") String description,
        @Schema(description = "Product image URL (trimmed)", maxLength = 500) String imageUrl,
        @Schema(description = "Maximum retail price", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0.01", maximum = "99999999.99", multipleOf = 0.01, example = "120.00") @NotNull @DecimalMin("0.01") BigDecimal mrp,
        @Schema(description = "Seller selling price", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0.01", maximum = "99999999.99", multipleOf = 0.01, example = "100.00") @NotNull @DecimalMin("0.01") BigDecimal sellerPrice,
        @Schema(description = "Additional discount percentage", minimum = "0", maximum = "100", multipleOf = 0.01, example = "5.00") @PositiveOrZero BigDecimal additionalDiscountPercent,
        @Schema(description = "Non-negative stock quantity", minimum = "0", example = "20") @PositiveOrZero Integer stock,
        @Schema(description = "Product unit (trimmed)", maxLength = 50, example = "kg") String unit,
        @Schema(description = "Search/category tags; comma-joined representation must fit 500 characters") List<String> tags,
        @Schema(description = "Whether the product is featured") Boolean isFeatured
) {}