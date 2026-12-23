package com.kuraliupdates.bazaar.dto.dailyhelp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DailyHelpProfessionalAvailabilityRequest(@Schema(description = "Availability state", allowableValues = {"AVAILABLE", "OFFLINE", "UNAVAILABLE"}, example = "AVAILABLE") @NotBlank @Pattern(regexp = "(?i)\\s*(AVAILABLE|OFFLINE|UNAVAILABLE)\\s*") String status, @Schema(description = "Locality served by the professional", maxLength = 150, example = "Kurali") @Size(max = 150) String locality) {}
