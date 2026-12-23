package com.kuraliupdates.bazaar.dto.address;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Address label, for example Home or Work", maxLength = 50) @Size(max = 50, message = "Label must be at most 50 characters")
        String label,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Primary address line", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, maxLength = 300) @NotBlank(message = "Address details are required")
        @Size(max = 300, message = "Address line must be at most 300 characters")
        String addressLine1,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Nearby landmark", maxLength = 200) @Size(max = 200, message = "Landmark must be at most 200 characters")
        String landmark,
        @Size(max = 500, message = "Formatted address must be at most 500 characters")
        String formattedAddress,
        @Size(max = 255, message = "Place ID must be at most 255 characters")
        String placeId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in decimal degrees", minimum = "-90", maximum = "90") Double latitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in decimal degrees", minimum = "-180", maximum = "180") Double longitude,
        Boolean isDefault
) {}
