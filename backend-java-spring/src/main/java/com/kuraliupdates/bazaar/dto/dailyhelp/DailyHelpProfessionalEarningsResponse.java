package com.kuraliupdates.bazaar.dto.dailyhelp;

import java.math.BigDecimal;

public record DailyHelpProfessionalEarningsResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "today in the daily help professional earnings response response") BigDecimal today,
        @io.swagger.v3.oas.annotations.media.Schema(description = "lifetime in the daily help professional earnings response response") BigDecimal lifetime,
        @io.swagger.v3.oas.annotations.media.Schema(description = "completed bookings in the daily help professional earnings response response") long completedBookings
) {}
