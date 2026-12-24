package com.kuraliupdates.bazaar.dto.auth;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Display name", maxLength = 150) @Size(max = 150, message = "Name must be at most 150 characters")
        String name,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Ten-digit Indian mobile number", pattern = "^[0-9]{10}$") @Pattern(regexp = "\\d{10}", message = "Please enter a valid 10-digit mobile number")
        String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Locality", maxLength = 150) @Size(max = 150, message = "Locality must be at most 150 characters")
        String locality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Postal address", maxLength = 500) @Size(max = 500, message = "Address must be at most 500 characters")
        String address,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Address line 1", maxLength = 300) @Size(max = 300, message = "Address line must be at most 300 characters")
        String addressLine1,
        @Size(max = 200, message = "Landmark must be at most 200 characters")
        String landmark,
        @Size(max = 500, message = "Formatted address must be at most 500 characters")
        String formattedAddress,
        @Size(max = 255, message = "Place ID must be at most 255 characters")
        String placeId,
        Double latitude,
        Double longitude
) {}
