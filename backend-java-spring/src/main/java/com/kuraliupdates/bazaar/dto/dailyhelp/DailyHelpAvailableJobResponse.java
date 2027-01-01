package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpBookingEntity;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Pre-assignment allowlist. Never serialize the buyer's booking or contact details here. */
public record DailyHelpAvailableJobResponse(
        @Schema(description = "Booking identifier used to accept this job") String id,
        @Schema(description = "Requested service identifier") String serviceId,
        @Schema(description = "Requested service name") String serviceName,
        @Schema(description = "Service locality, without the street address") String locality,
        @Schema(description = "Scheduled start of the service") LocalDateTime scheduledStart,
        @Schema(description = "Requested duration in hours") BigDecimal requestedHours,
        @Schema(description = "Estimated booking total before assignment") BigDecimal estimatedTotal,
        @Schema(description = "Unassigned booking status") String status
) {
    public static DailyHelpAvailableJobResponse from(DailyHelpBookingEntity booking) {
        return new DailyHelpAvailableJobResponse(booking.getBookingId(), booking.getService().getServiceId(),
                booking.getService().getName(), booking.getLocality(), booking.getScheduledStart(),
                booking.getRequestedHours(), booking.getEstimatedTotal(), booking.getStatus());
    }
}
