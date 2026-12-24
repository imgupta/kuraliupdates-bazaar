package com.kuraliupdates.bazaar.dto.dailyhelp;

import com.kuraliupdates.bazaar.entity.DailyHelpBookingEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DailyHelpBookingResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Identifier in the daily help booking response response") String id,
        @io.swagger.v3.oas.annotations.media.Schema(description = "service id in the daily help booking response response") String serviceId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "service name in the daily help booking response response") String serviceName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer name in the daily help booking response response") String buyerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer phone in the daily help booking response response") String buyerPhone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Address in the daily help booking response response") String address,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the daily help booking response response") String locality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "scheduled start in the daily help booking response response") LocalDateTime scheduledStart,
        @io.swagger.v3.oas.annotations.media.Schema(description = "requested hours in the daily help booking response response") BigDecimal requestedHours,
        @io.swagger.v3.oas.annotations.media.Schema(description = "hourly rate in the daily help booking response response") BigDecimal hourlyRate,
        @io.swagger.v3.oas.annotations.media.Schema(description = "estimated total in the daily help booking response response") BigDecimal estimatedTotal,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the daily help booking response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional id in the daily help booking response response") String professionalId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional name in the daily help booking response response") String professionalName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "professional phone in the daily help booking response response") String professionalPhone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "start otp in the daily help booking response response") String startOtp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "otp verified at in the daily help booking response response") LocalDateTime otpVerifiedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "service started at in the daily help booking response response") LocalDateTime serviceStartedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "service completed at in the daily help booking response response") LocalDateTime serviceCompletedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "completion otp in the daily help booking response response") String completionOtp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "completion override reason in the daily help booking response response") String completionOverrideReason,
        @io.swagger.v3.oas.annotations.media.Schema(description = "completion override at in the daily help booking response response") LocalDateTime completionOverrideAt
) {
    public static DailyHelpBookingResponse from(DailyHelpBookingEntity b, boolean exposeOtp) {
        return new DailyHelpBookingResponse(
                b.getBookingId(), b.getService().getServiceId(), b.getService().getName(),
                b.getBuyerName(), b.getBuyerPhone(), b.getAddress(), b.getLocality(),
                b.getScheduledStart(), b.getRequestedHours(), b.getHourlyRate(), b.getEstimatedTotal(),
                b.getStatus(),
                b.getProfessional() == null ? null : b.getProfessional().getProfessionalId(),
                b.getProfessional() == null ? null : b.getProfessional().getFullName(),
                b.getProfessional() == null ? null : b.getProfessional().getPhone(),
                exposeOtp ? b.getStartOtp() : null,
                b.getOtpVerifiedAt(), b.getServiceStartedAt(), b.getServiceCompletedAt(),
                exposeOtp && "IN_PROGRESS".equals(b.getStatus()) ? b.getCompletionOtp() : null,
                b.getCompletionOverrideReason(), b.getCompletionOverrideAt()
        );
    }
}
