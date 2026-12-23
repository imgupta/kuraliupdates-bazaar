package com.kuraliupdates.bazaar.dto.dailyhelp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record DailyHelpServiceAdminRequest(
        @Schema(description = "Service category", example = "CLEANING") @NotBlank @Size(max = 100) String category,
        @Schema(description = "Service display name", example = "Home cleaning") @NotBlank @Size(max = 150) String name,
        @Schema(description = "Service description", maxLength = 1000) @Size(max = 1000) String description,
        @Schema(description = "Pricing unit", example = "HOUR") @NotBlank @Size(max = 20) String pricingUnit,
        @Schema(description = "Hourly service price", minimum = "0.01", example = "250.00") @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal pricePerHour,
        @Schema(description = "Minimum billable hours", minimum = "1", example = "1") @NotNull @Min(1) Integer minHours,
        @Schema(description = "Service image URL", maxLength = 500) @Size(max = 500) String imageUrl,
        @Schema(description = "1 enables the service; 0 disables it", minimum = "0", maximum = "1", example = "1") @NotNull @Min(0) @Max(1) Integer active
) { }
