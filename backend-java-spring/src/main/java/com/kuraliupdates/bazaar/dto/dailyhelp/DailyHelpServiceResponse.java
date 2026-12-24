package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpServiceEntity;
import java.math.BigDecimal;

public record DailyHelpServiceResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Identifier in the daily help service response response") String id,
        @io.swagger.v3.oas.annotations.media.Schema(description = "category in the daily help service response response") String category,
        @io.swagger.v3.oas.annotations.media.Schema(description = "name in the daily help service response response") String name,
        @io.swagger.v3.oas.annotations.media.Schema(description = "description in the daily help service response response") String description,
        @io.swagger.v3.oas.annotations.media.Schema(description = "pricing unit in the daily help service response response") String pricingUnit,
        @io.swagger.v3.oas.annotations.media.Schema(description = "price per hour in the daily help service response response") BigDecimal pricePerHour,
        @io.swagger.v3.oas.annotations.media.Schema(description = "min hours in the daily help service response response") Integer minHours,
        @io.swagger.v3.oas.annotations.media.Schema(description = "image url in the daily help service response response") String imageUrl,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Whether the record is active in the daily help service response response") boolean active
) {
    public static DailyHelpServiceResponse from(DailyHelpServiceEntity s) {
        return new DailyHelpServiceResponse(
                s.getServiceId(), s.getCategory(), s.getName(), s.getDescription(),
                s.getPricingUnit(), s.getPricePerHour(), s.getMinHours(), s.getImageUrl(),
                Integer.valueOf(1).equals(s.getActive())
        );
    }
}
