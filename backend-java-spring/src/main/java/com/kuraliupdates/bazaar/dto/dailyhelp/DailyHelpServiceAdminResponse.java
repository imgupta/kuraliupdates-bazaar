package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpServiceEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DailyHelpServiceAdminResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Identifier in the daily help service admin response response") String id, @io.swagger.v3.oas.annotations.media.Schema(description = "category in the daily help service admin response response") String category, @io.swagger.v3.oas.annotations.media.Schema(description = "Name in the daily help service admin response response") String name, @io.swagger.v3.oas.annotations.media.Schema(description = "description in the daily help service admin response response") String description, @io.swagger.v3.oas.annotations.media.Schema(description = "pricing unit in the daily help service admin response response") String pricingUnit,
        @io.swagger.v3.oas.annotations.media.Schema(description = "price per hour in the daily help service admin response response") BigDecimal pricePerHour, @io.swagger.v3.oas.annotations.media.Schema(description = "min hours in the daily help service admin response response") Integer minHours, @io.swagger.v3.oas.annotations.media.Schema(description = "image url in the daily help service admin response response") String imageUrl, @io.swagger.v3.oas.annotations.media.Schema(description = "active in the daily help service admin response response") Integer active,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Creation timestamp in the daily help service admin response response") LocalDateTime createdAt, @io.swagger.v3.oas.annotations.media.Schema(description = "Last update timestamp in the daily help service admin response response") LocalDateTime updatedAt
) {
    public static DailyHelpServiceAdminResponse from(DailyHelpServiceEntity s) {
        return new DailyHelpServiceAdminResponse(s.getServiceId(), s.getCategory(), s.getName(), s.getDescription(),
                s.getPricingUnit(), s.getPricePerHour(), s.getMinHours(), s.getImageUrl(), s.getActive(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
