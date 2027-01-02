package com.kuraliupdates.bazaar.dto.dailyhelp;

import java.math.BigDecimal;

public record DailyHelpProfessionalEarningsResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Sum of completed booking estimates since server-local midnight, before commission. Does not verify collection or payout.") BigDecimal today,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Sum of all completed booking estimates before commission. Does not verify collection or payout.") BigDecimal lifetime,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Completed booking count, independent of payment status.") long completedBookings
) {}
