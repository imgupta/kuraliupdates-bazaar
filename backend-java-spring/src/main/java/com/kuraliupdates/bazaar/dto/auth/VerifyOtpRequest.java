package com.kuraliupdates.bazaar.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email address or mobile number being verified", example = "buyer@example.in") String identifier,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Six-digit OTP for the selected contact channel", example = "123456") String otp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Contact channel: EMAIL or PHONE", allowableValues = {"EMAIL", "PHONE"}, example = "EMAIL") String type,
        @io.swagger.v3.oas.annotations.media.Schema(description = "OTP flow purpose, such as LOGIN or registration", example = "LOGIN") String mode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Account holder name for registration (trimmed)", maxLength = 150) String name,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Registration role", allowableValues = {"BUYER", "SELLER", "DELIVERY", "PROFESSIONAL"}, example = "BUYER") String role,
        String locality,
        String address,
        String addressLine1,
        String landmark,
        String formattedAddress,
        String placeId,
        Double latitude,
        Double longitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email contact for registration", example = "buyer@example.in") @Email(message = "Please enter a valid email address")
        String email,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Ten-digit Indian mobile number", pattern = "^[0-9]{10}$", example = "9876543210") @Pattern(regexp = "\\d{10}", message = "Please enter a valid 10-digit mobile number")
        String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email OTP when email verification is enabled") String emailOtp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Mobile OTP when phone verification is enabled") String phoneOtp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Verified seller registration lead reference when required for seller onboarding") String leadId,
        String storeName,
        String category,
        String vehicleType,
        String vehicleNumber,
        String licenseNumber,
        String businessType,
        String registeredBusinessName,
        String shopNumber,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Ward number (trimmed); maximum 30 characters for delivery and Daily Help, 40 for seller") String wardNumber,
        String streetLocality,
        String pinCode,
        String gstNumber,
        String fssaiNumber,
        String fssaiLicenseType,
        String fssaiExpiryDate,
        String openingTime,
        String closingTime,
        String weeklyClosedDay,
        Integer preparationMinutes,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Explicit acceptance of the seller agreement when registering as a seller") Boolean agreementAccepted,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Version of the seller agreement accepted") String agreementVersion
) {}
