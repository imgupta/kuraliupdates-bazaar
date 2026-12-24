package com.kuraliupdates.bazaar.dto.admin;

import java.time.LocalDateTime;

public record AdminBuyerResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "User identifier in the admin buyer response response") String userId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Name in the admin buyer response response") String name,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the admin buyer response response") String email,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the admin buyer response response") String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the admin buyer response response") String locality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Address in the admin buyer response response") String address,
        @io.swagger.v3.oas.annotations.media.Schema(description = "formatted address in the admin buyer response response") String formattedAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Verification flag in the admin buyer response response") Integer isVerified,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Creation timestamp in the admin buyer response response") LocalDateTime createdAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "last login in the admin buyer response response") LocalDateTime lastLogin
) {}
