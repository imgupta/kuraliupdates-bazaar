package com.kuraliupdates.bazaar.dto.dailyhelp;

import java.util.List;

public record DailyHelpProfessionalDashboardResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional in the daily help professional dashboard response response") DailyHelpProfessionalResponse professional,
        @io.swagger.v3.oas.annotations.media.Schema(description = "earnings in the daily help professional dashboard response response") DailyHelpProfessionalEarningsResponse earnings,
        @io.swagger.v3.oas.annotations.media.Schema(description = "jobs in the daily help professional dashboard response response") List<DailyHelpBookingResponse> jobs
) {}
