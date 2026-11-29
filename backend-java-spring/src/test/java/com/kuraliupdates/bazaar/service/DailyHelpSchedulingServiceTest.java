package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DailyHelpBookingEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalSlotEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DailyHelpBookingRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalSlotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DailyHelpSchedulingServiceTest {
    @Mock private DailyHelpProfessionalRepository professionalRepository;
    @Mock private DailyHelpBookingRepository bookingRepository;
    @Mock private DailyHelpProfessionalSlotRepository slotRepository;
    @InjectMocks private DailyHelpSchedulingService schedulingService;

    @Test
    void availableSlotsRejectsInvalidDurationBeforeQueryingRepository() {
        ApiException error = assertThrows(ApiException.class,
                () -> schedulingService.getAvailableSlots(LocalDate.now().plusDays(1), "Kurali",
                        new BigDecimal("1.1")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(slotRepository);
    }

    @Test
    void cancellingSlotWithActiveBookingIsRejected() {
        DailyHelpProfessionalEntity professional = professional();
        DailyHelpProfessionalSlotEntity slot = slot(professional);
        DailyHelpBookingEntity booking = DailyHelpBookingEntity.builder()
                .bookingId("BOOK-ACTIVE")
                .professional(professional)
                .scheduledStart(slot.getSlotDate().atTime(10, 30))
                .requestedHours(BigDecimal.ONE)
                .status("IN_PROGRESS")
                .build();
        when(slotRepository.findLockedBySlotId("SLOT-1")).thenReturn(Optional.of(slot));
        when(professionalRepository.findLockedByProfessionalId("DHP-1")).thenReturn(Optional.of(professional));
        when(bookingRepository
                .findByProfessionalProfessionalIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                        eq("DHP-1"), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(booking));

        ApiException error = assertThrows(ApiException.class,
                () -> schedulingService.cancelProfessionalSlot("DHP-1", "SLOT-1"));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("AVAILABLE", slot.getStatus());
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancellingSlotWithoutActiveBookingMarksItCancelled() {
        DailyHelpProfessionalEntity professional = professional();
        DailyHelpProfessionalSlotEntity slot = slot(professional);
        when(slotRepository.findLockedBySlotId("SLOT-1")).thenReturn(Optional.of(slot));
        when(professionalRepository.findLockedByProfessionalId("DHP-1")).thenReturn(Optional.of(professional));
        when(bookingRepository
                .findByProfessionalProfessionalIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                        eq("DHP-1"), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of());
        when(slotRepository.save(any(DailyHelpProfessionalSlotEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = schedulingService.cancelProfessionalSlot("DHP-1", "SLOT-1");

        assertEquals("CANCELLED", response.status());
        assertEquals("CANCELLED", slot.getStatus());
        verify(slotRepository).save(slot);
    }

    @Test
    void cancelledSlotDoesNotBlockCreatingAnOverlappingWindow() {
        DailyHelpProfessionalEntity professional = professional();
        LocalDate date = LocalDate.now().plusDays(2);
        DailyHelpProfessionalSlotEntity cancelled = DailyHelpProfessionalSlotEntity.builder()
                .slotId("SLOT-CANCELLED").professional(professional).slotDate(date)
                .startTime(LocalTime.of(10, 0)).endTime(LocalTime.of(12, 0))
                .status("CANCELLED").build();
        when(professionalRepository.findLockedByProfessionalId("DHP-1")).thenReturn(Optional.of(professional));
        when(slotRepository.findByProfessionalProfessionalIdAndSlotDateOrderByStartTimeAsc("DHP-1", date))
                .thenReturn(List.of(cancelled));
        when(slotRepository.save(any(DailyHelpProfessionalSlotEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = schedulingService.createProfessionalSlot("DHP-1",
                new com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotRequest(
                        date, LocalTime.of(10, 30), LocalTime.of(11, 30)));

        assertEquals("AVAILABLE", response.status());
        verify(slotRepository).save(any(DailyHelpProfessionalSlotEntity.class));
    }

    private DailyHelpProfessionalEntity professional() {
        return DailyHelpProfessionalEntity.builder()
                .professionalId("DHP-1").fullName("Helper").phone("9876500000")
                .currentLocality("Kurali").status("AVAILABLE").verified(1).build();
    }

    private DailyHelpProfessionalSlotEntity slot(DailyHelpProfessionalEntity professional) {
        return DailyHelpProfessionalSlotEntity.builder()
                .slotId("SLOT-1").professional(professional)
                .slotDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0)).endTime(LocalTime.of(12, 0))
                .status("AVAILABLE").build();
    }
}
