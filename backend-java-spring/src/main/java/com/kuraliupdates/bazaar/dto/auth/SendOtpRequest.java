package com.kuraliupdates.bazaar.dto.auth;

import jakarta.validation.constraints.NotBlank;

public record SendOtpRequest(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email address or mobile number to receive the verification code", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, example = "buyer@example.in") @NotBlank(message = "Email address or mobile number is required")
        String identifier,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Contact channel: EMAIL or PHONE", allowableValues = {"EMAIL", "PHONE"}, example = "EMAIL") String type,
        @io.swagger.v3.oas.annotations.media.Schema(description = "OTP purpose, such as LOGIN or registration", example = "LOGIN") String mode
) {}
