package com.kuraliupdates.bazaar.dto.dailyhelp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DailyHelpProfessionalAvailabilityRequest(@NotBlank @Pattern(regexp = "(?i)\\s*(AVAILABLE|OFFLINE|UNAVAILABLE)\\s*") String status, @Size(max = 150) String locality) {}
