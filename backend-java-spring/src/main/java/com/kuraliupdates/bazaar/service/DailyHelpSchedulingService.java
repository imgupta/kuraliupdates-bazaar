package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotResponse;
import com.kuraliupdates.bazaar.entity.DailyHelpBookingEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalSlotEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DailyHelpBookingRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Owns Daily Help availability-window discovery and professional slot management.
 *
 * Booking creation and its professional-row locking remain in DailyHelpService so
 * the booking lifecycle and overlap check continue to share one transaction.
 */
@Service
@RequiredArgsConstructor
public class DailyHelpSchedulingService {
    private final DailyHelpProfessionalRepository professionalRepository;
    private final DailyHelpBookingRepository bookingRepository;
    private final DailyHelpProfessionalSlotRepository slotRepository;

    @Transactional(readOnly = true)
    public List<DailyHelpSlotResponse> getAvailableSlots(LocalDate date, String locality, BigDecimal requestedHours) {
        if (date == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Booking date is required");
        if (requestedHours == null || requestedHours.compareTo(BigDecimal.ONE) < 0
                || requestedHours.compareTo(BigDecimal.valueOf(12)) > 0
                || requestedHours.multiply(BigDecimal.valueOf(60)).remainder(BigDecimal.valueOf(15))
                        .compareTo(BigDecimal.ZERO) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Booking duration must be between 1 and 12 hours in 15-minute increments");
        }

        // Daily Help operates on India local time, independent of the Render host timezone.
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        long requestedMinutes = requestedHours.multiply(BigDecimal.valueOf(60)).longValue();
        return slotRepository.findAvailableForDate(date, locality == null || locality.isBlank() ? null : locality.trim(), LocalTime.MIN, LocalTime.MAX)
                .stream()
                .filter(slot -> hasBookableWindow(
                        slot.getSlotDate().atTime(slot.getStartTime()),
                        slot.getSlotDate().atTime(slot.getEndTime()),
                        now,
                        requestedMinutes))
                .map(DailyHelpSlotResponse::from)
                .toList();
    }

    static boolean hasBookableWindow(LocalDateTime windowStart, LocalDateTime windowEnd,
                                     LocalDateTime now, long requestedMinutes) {
        // A full-day window commonly starts at 00:00. Do not discard it just
        // because that start time has passed; find the next valid 15-minute start.
        LocalDateTime earliest = windowStart.isBefore(now) ? now : windowStart;
        int minuteOfDay = earliest.getHour() * 60 + earliest.getMinute();
        int nextQuarterHour = ((minuteOfDay + 14) / 15) * 15;
        LocalDateTime candidateStart = earliest.toLocalDate().atStartOfDay().plusMinutes(nextQuarterHour);
        return !candidateStart.plusMinutes(requestedMinutes).isAfter(windowEnd);
    }

    @Transactional(readOnly = true)
    public List<DailyHelpSlotResponse> getProfessionalSlots(String professionalId, LocalDate date) {
        getProfessionalEntity(professionalId);
        return slotRepository.findByProfessionalProfessionalIdAndSlotDateOrderByStartTimeAsc(professionalId, date)
                .stream().map(DailyHelpSlotResponse::from).toList();
    }

    @Transactional
    public DailyHelpSlotResponse createProfessionalSlot(String professionalId, DailyHelpSlotRequest request) {
        // Serialize slot creation for one professional to prevent overlapping slots under concurrent requests.
        DailyHelpProfessionalEntity professional = professionalRepository.findLockedByProfessionalId(professionalId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional not found"));
        LocalDate indiaToday = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        LocalTime indiaNow = LocalTime.now(ZoneId.of("Asia/Kolkata"));
        if (request.slotDate().isBefore(indiaToday)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Slot date must be today or a future date");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Slot end time must be after start time");
        }
        if (request.slotDate().equals(indiaToday) && request.startTime().isBefore(indiaNow)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Slot start time must be in the future");
        }

        List<DailyHelpProfessionalSlotEntity> existing =
                slotRepository.findByProfessionalProfessionalIdAndSlotDateOrderByStartTimeAsc(professionalId, request.slotDate());
        boolean overlaps = existing.stream().anyMatch(s ->
                !"CANCELLED".equals(s.getStatus())
                        && request.startTime().isBefore(s.getEndTime())
                        && request.endTime().isAfter(s.getStartTime()));
        if (overlaps) {
            throw new ApiException(HttpStatus.CONFLICT, "This timing overlaps an existing slot");
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        DailyHelpProfessionalSlotEntity slot = DailyHelpProfessionalSlotEntity.builder()
                .slotId("DHS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .professional(professional)
                .slotDate(request.slotDate())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .status("AVAILABLE")
                .createdAt(now)
                .updatedAt(now)
                .build();
        return DailyHelpSlotResponse.from(slotRepository.save(slot));
    }

    @Transactional
    public DailyHelpSlotResponse cancelProfessionalSlot(String professionalId, String slotId) {
        DailyHelpProfessionalSlotEntity slot = slotRepository.findLockedBySlotId(slotId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help slot not found"));
        if (!slot.getProfessional().getProfessionalId().equals(professionalId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage your own Daily Help slots");
        }
        if ("BOOKED".equals(slot.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "A booked legacy slot cannot be removed");
        }
        DailyHelpProfessionalEntity lockedProfessional = professionalRepository
                .findLockedByProfessionalId(professionalId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional not found"));
        LocalDateTime windowStart = slot.getSlotDate().atTime(slot.getStartTime());
        LocalDateTime windowEnd = slot.getSlotDate().atTime(slot.getEndTime());
        boolean hasActiveBooking = bookingRepository
                .findByProfessionalProfessionalIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                        lockedProfessional.getProfessionalId(), slot.getSlotDate().atStartOfDay(),
                        slot.getSlotDate().plusDays(1).atStartOfDay())
                .stream()
                .filter(existing -> List.of("PROFESSIONAL_ASSIGNED", "ARRIVING", "READY_TO_START", "IN_PROGRESS")
                        .contains(existing.getStatus()))
                .anyMatch(existing -> {
                    LocalDateTime existingEnd = existing.getScheduledStart().plusMinutes(
                            existing.getRequestedHours().multiply(BigDecimal.valueOf(60)).longValue());
                    return existing.getScheduledStart().isBefore(windowEnd)
                            && existingEnd.isAfter(windowStart);
                });
        if (hasActiveBooking) {
            throw new ApiException(HttpStatus.CONFLICT, "This availability window contains an active booking and cannot be removed");
        }
        slot.setStatus("CANCELLED");
        slot.setUpdatedAt(LocalDateTime.now());
        return DailyHelpSlotResponse.from(slotRepository.save(slot));
    }
    private DailyHelpProfessionalEntity getProfessionalEntity(String professionalId) {
        return professionalRepository.findById(professionalId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional not found"));
    }
}
