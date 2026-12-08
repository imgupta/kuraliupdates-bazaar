package com.kuraliupdates.bazaar.dto.dailyhelp;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record DailyHelpServiceAdminRequest(
        @NotBlank @Size(max = 100) String category,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotBlank @Size(max = 20) String pricingUnit,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal pricePerHour,
        @NotNull @Min(1) Integer minHours,
        @Size(max = 500) String imageUrl,
        @NotNull @Min(0) @Max(1) Integer active
) { }
