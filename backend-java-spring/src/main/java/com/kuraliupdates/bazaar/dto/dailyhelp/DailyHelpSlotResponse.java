package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalSlotEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record DailyHelpSlotResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "slot id in the daily help slot response response") String slotId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional id in the daily help slot response response") String professionalId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional name in the daily help slot response response") String professionalName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "locality in the daily help slot response response") String locality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "slot date in the daily help slot response response") LocalDate slotDate,
        @io.swagger.v3.oas.annotations.media.Schema(description = "start time in the daily help slot response response") LocalTime startTime,
        @io.swagger.v3.oas.annotations.media.Schema(description = "end time in the daily help slot response response") LocalTime endTime,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the daily help slot response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "booking id in the daily help slot response response") String bookingId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the daily help slot response response") String rating
) {
    public static DailyHelpSlotResponse from(DailyHelpProfessionalSlotEntity s) {
        BigDecimal rating = s.getProfessional().getRating();
        return new DailyHelpSlotResponse(
                s.getSlotId(),
                s.getProfessional().getProfessionalId(),
                s.getProfessional().getFullName(),
                s.getProfessional().getCurrentLocality(),
                s.getSlotDate(),
                s.getStartTime(),
                s.getEndTime(),
                s.getStatus(),
                s.getBookingId(),
                rating == null ? "0.00" : rating.toPlainString()
        );
    }
}