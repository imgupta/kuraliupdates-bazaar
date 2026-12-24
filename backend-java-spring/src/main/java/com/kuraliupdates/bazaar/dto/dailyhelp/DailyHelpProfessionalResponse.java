package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;

public record DailyHelpProfessionalResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional id in the daily help professional response response") String professionalId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "User identifier in the daily help professional response response") String userId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "full name in the daily help professional response response") String fullName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the daily help professional response response") String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the daily help professional response response") String rating,
        @io.swagger.v3.oas.annotations.media.Schema(description = "review count in the daily help professional response response") Integer reviewCount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "current locality in the daily help professional response response") String currentLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the daily help professional response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "verified in the daily help professional response response") boolean verified,
        @io.swagger.v3.oas.annotations.media.Schema(description = "registered at in the daily help professional response response") java.time.LocalDateTime registeredAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Last update timestamp in the daily help professional response response") java.time.LocalDateTime updatedAt
) {
    public static DailyHelpProfessionalResponse from(DailyHelpProfessionalEntity p) {
        return new DailyHelpProfessionalResponse(
                p.getProfessionalId(), p.getUserId(), p.getFullName(), p.getPhone(),
                p.getRating() == null ? "0.00" : p.getRating().toPlainString(),
                p.getReviewCount(), p.getCurrentLocality(), p.getStatus(),
                Integer.valueOf(1).equals(p.getVerified()), p.getRegisteredAt(), p.getUpdatedAt());
    }
}
