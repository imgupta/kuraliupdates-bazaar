package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpBookingRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpAvailableJobResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpBookingResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpStartRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpCompleteRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpStatusRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalAvailabilityRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalRegistrationRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalEarningsResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotResponse;
import com.kuraliupdates.bazaar.service.DailyHelpService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.LocalDate;
import java.math.BigDecimal;

@RestController
@RequestMapping("/daily-help")
@RequiredArgsConstructor
public class DailyHelpController {
    private final DailyHelpService dailyHelpService;
    private final com.kuraliupdates.bazaar.service.E2eRunTagging e2eRunTagging;

    @GetMapping("/services")
    public ResponseEntity<List<DailyHelpServiceResponse>> services() {
        return ResponseEntity.ok(dailyHelpService.getActiveServices());
    }

    @PostMapping("/bookings")
    public ResponseEntity<DailyHelpBookingResponse> createBooking(
            @Valid @RequestBody DailyHelpBookingRequest request,
            @RequestHeader(value = "X-E2E-Run-Id", required = false) String runId,
            @RequestHeader(value = "X-E2E-Flow-Token", required = false) String e2eToken,
            Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, "BUYER");
        if (!samePhone(user.getPhone(), request.buyerPhone())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only create a Daily Help booking for your own account");
        }
        if (user.getName() == null || user.getName().isBlank()) {
            throw new ApiException(HttpStatus.CONFLICT, "Complete your account name before creating a Daily Help booking");
        }
        // The buyer identity is authoritative from the verified session. The
        // request may choose a service address, but cannot impersonate another
        // person by supplying a different name or phone number.
        DailyHelpBookingRequest authenticatedRequest = new DailyHelpBookingRequest(
                request.serviceId(), user.getName().trim(), user.getPhone(), request.address(),
                request.locality(), request.scheduledStart(), request.requestedHours(), request.slotId());
        String e2eRunId = e2eRunTagging.optionalRunId(runId, e2eToken);
        return ResponseEntity.ok(dailyHelpService.createBooking(authenticatedRequest, e2eRunId));
    }

    @GetMapping("/availability")
    public ResponseEntity<List<DailyHelpSlotResponse>> availability(
            @RequestParam LocalDate date,
            @RequestParam BigDecimal requestedHours,
            @RequestParam(required = false) String locality) {
        return ResponseEntity.ok(dailyHelpService.getAvailableSlots(date, locality, requestedHours));
    }

    @PostMapping("/professionals/register")
    public ResponseEntity<DailyHelpProfessionalResponse> registerProfessional(
            @Valid @RequestBody DailyHelpProfessionalRegistrationRequest request, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        if (!samePhone(user.getPhone(), request.phone())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Professional registration must match the authenticated account");
        }
        return ResponseEntity.ok(dailyHelpService.registerProfessional(user.getUserId(), request));
    }

    @GetMapping("/professionals/by-phone/{phone}")
    public ResponseEntity<DailyHelpProfessionalResponse> professionalByPhone(@PathVariable String phone, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        if (!samePhone(user.getPhone(), phone)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access your own professional profile");
        }
        return ResponseEntity.ok(dailyHelpService.getProfessionalByUserId(user.getUserId()));
    }

    @PostMapping("/professionals/{professionalId}/availability")
    public ResponseEntity<DailyHelpProfessionalResponse> availability(
            @PathVariable String professionalId,
            @Valid @RequestBody DailyHelpProfessionalAvailabilityRequest request, Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.updateProfessionalAvailability(professionalId, request));
    }

    @GetMapping("/professionals/{professionalId}/slots")
    public ResponseEntity<List<DailyHelpSlotResponse>> professionalSlots(
            @PathVariable String professionalId,
            @RequestParam LocalDate date,
            Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.getProfessionalSlots(professionalId, date));
    }

    @PostMapping("/professionals/{professionalId}/slots")
    public ResponseEntity<DailyHelpSlotResponse> createProfessionalSlot(
            @PathVariable String professionalId,
            @Valid @RequestBody DailyHelpSlotRequest request,
            Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.createProfessionalSlot(professionalId, request));
    }

    @DeleteMapping("/professionals/{professionalId}/slots/{slotId}")
    public ResponseEntity<DailyHelpSlotResponse> cancelProfessionalSlot(
            @PathVariable String professionalId,
            @PathVariable String slotId,
            Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.cancelProfessionalSlot(professionalId, slotId));
    }

    @GetMapping("/professionals/{professionalId}/jobs/available")
    public ResponseEntity<List<DailyHelpAvailableJobResponse>> availableJobs(@PathVariable String professionalId, Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.getAvailableJobs(professionalId));
    }

    @PostMapping("/professionals/{professionalId}/jobs/{bookingId}/accept")
    public ResponseEntity<DailyHelpBookingResponse> acceptJob(
            @PathVariable String professionalId, @PathVariable String bookingId, Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.acceptJob(professionalId, bookingId));
    }

    @GetMapping("/professionals/{professionalId}/jobs")
    public ResponseEntity<List<DailyHelpBookingResponse>> professionalJobs(@PathVariable String professionalId, Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.getProfessionalJobs(professionalId));
    }

    @GetMapping("/professionals/{professionalId}/earnings")
    public ResponseEntity<DailyHelpProfessionalEarningsResponse> earnings(@PathVariable String professionalId, Authentication authentication) {
        requireOwnProfessional(authentication, professionalId);
        return ResponseEntity.ok(dailyHelpService.getProfessionalEarnings(professionalId));
    }

    @GetMapping("/bookings")
    public ResponseEntity<List<DailyHelpBookingResponse>> getBuyerBookings(
            @RequestParam String buyerPhone, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        if (!hasRole(authentication, "BUYER") || !samePhone(user.getPhone(), buyerPhone)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access your own Daily Help bookings");
        }
        return ResponseEntity.ok(dailyHelpService.getBookingsForBuyer(user.getPhone()));
    }

    @GetMapping("/bookings/latest")
    public ResponseEntity<DailyHelpBookingResponse> getLatestBooking(@RequestParam String buyerPhone, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        if (!hasRole(authentication, "BUYER") || !samePhone(user.getPhone(), buyerPhone)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access your own Daily Help bookings");
        }
        return ResponseEntity.ok(dailyHelpService.getLatestBooking(user.getPhone()));
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public ResponseEntity<DailyHelpBookingResponse> cancelBuyerBooking(
            @PathVariable String bookingId, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, "BUYER");
        return ResponseEntity.ok(dailyHelpService.cancelBookingForBuyer(bookingId, user));
    }

    @GetMapping("/bookings/{bookingId}")
    public ResponseEntity<DailyHelpBookingResponse> getBooking(@PathVariable String bookingId, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        if (!hasRole(authentication, "BUYER") && !hasRole(authentication, "PROFESSIONAL")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The active session cannot access Daily Help bookings");
        }
        return ResponseEntity.ok(dailyHelpService.getBookingForUser(bookingId, user));
    }

    @PostMapping("/bookings/{bookingId}/status")
    public ResponseEntity<DailyHelpBookingResponse> updateStatus(
            @PathVariable String bookingId,
            @Valid @RequestBody DailyHelpStatusRequest request, Authentication authentication) {
        requireOwnProfessional(authentication, request.professionalId());
        return ResponseEntity.ok(dailyHelpService.updateStatus(bookingId, request.professionalId(), request.status()));
    }

    @PostMapping("/bookings/{bookingId}/start")
    public ResponseEntity<DailyHelpBookingResponse> startBooking(
            @PathVariable String bookingId,
            @Valid @RequestBody DailyHelpStartRequest request, Authentication authentication) {
        requireOwnProfessional(authentication, request.professionalId());
        return ResponseEntity.ok(dailyHelpService.startBooking(bookingId, request));
    }

    @PostMapping("/bookings/{bookingId}/complete")
    public ResponseEntity<DailyHelpBookingResponse> completeBooking(
            @PathVariable String bookingId,
            @Valid @RequestBody DailyHelpCompleteRequest request, Authentication authentication) {
        requireOwnProfessional(authentication, request.professionalId());
        return ResponseEntity.ok(dailyHelpService.completeBooking(bookingId, request));
    }

    private UserEntity requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "An authenticated session is required");
        }
        return user;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities() != null
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equalsIgnoreCase(authority.getAuthority()));
    }

    private void requireRole(Authentication authentication, String role) {
        if (!hasRole(authentication, role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The active session is not authorized for " + role + " actions");
        }
    }

    private void requireOwnProfessional(Authentication authentication, String professionalId) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, "PROFESSIONAL");
        // A user may own multiple marketplace profiles. Authorization for Daily Help
        // is based on the immutable authenticated user ID -> professional profile mapping, not
        // the primary USERS.ROLE value.
        DailyHelpProfessionalResponse profile = dailyHelpService.getProfessionalByUserId(user.getUserId());
        if (profile == null || !profile.professionalId().equals(professionalId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage your own professional account");
        }
    }

    private boolean samePhone(String left, String right) {
        if (left == null || right == null) return false;
        String a = left.replaceAll("\\D", "");
        String b = right.replaceAll("\\D", "");
        return !a.isBlank() && a.equals(b);
    }
}
