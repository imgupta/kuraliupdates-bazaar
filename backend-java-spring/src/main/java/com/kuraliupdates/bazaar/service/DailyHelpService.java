package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpBookingRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpAvailableJobResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpBookingResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpStartRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpCompleteRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalAvailabilityRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalEarningsResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalRegistrationRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpSlotResponse;
import com.kuraliupdates.bazaar.entity.DailyHelpBookingEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalSlotEntity;
import com.kuraliupdates.bazaar.entity.DailyHelpServiceEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DailyHelpBookingRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpServiceRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DailyHelpService {
    private final DailyHelpServiceRepository serviceRepository;
    private final DailyHelpProfessionalRepository professionalRepository;
    private final DailyHelpBookingRepository bookingRepository;
    private final DailyHelpProfessionalSlotRepository slotRepository;
    private final JdbcTemplate jdbcTemplate;
    private final DailyHelpSchedulingService schedulingService;
    private final DailyHelpOtpGenerator otpGenerator = new DailyHelpOtpGenerator();

    private int getTurnaroundBufferMinutes() {
        try {
            Integer configured = jdbcTemplate.queryForObject(
                    "SELECT TO_NUMBER(CONFIG_VALUE) FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY = ?",
                    Integer.class, "DAILY_HELP_TURNAROUND_MINUTES");
            return configured == null ? 15 : configured;
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            return 15;
        }
    }

    @Transactional(readOnly = true)
    public List<DailyHelpServiceResponse> getActiveServices() {
        return serviceRepository.findByActiveOrderByCategoryAscNameAsc(1).stream().map(DailyHelpServiceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DailyHelpServiceAdminResponse> getAllServicesForAdmin() {
        return serviceRepository.findAll(org.springframework.data.domain.Sort.by("category").ascending().and(org.springframework.data.domain.Sort.by("name").ascending()))
                .stream().map(DailyHelpServiceAdminResponse::from).toList();
    }

    @Transactional
    public DailyHelpServiceAdminResponse createService(DailyHelpServiceAdminRequest request) {
        String id = "DH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        DailyHelpServiceEntity service = DailyHelpServiceEntity.builder()
                .serviceId(id).category(request.category().trim()).name(request.name().trim())
                .description(request.description() == null ? null : request.description().trim())
                .pricingUnit(request.pricingUnit().trim().toUpperCase()).pricePerHour(request.pricePerHour())
                .minHours(request.minHours()).imageUrl(request.imageUrl()).active(request.active())
                .createdAt(now).updatedAt(now).build();
        return DailyHelpServiceAdminResponse.from(serviceRepository.save(service));
    }

    @Transactional
    public DailyHelpServiceAdminResponse updateService(String serviceId, DailyHelpServiceAdminRequest request) {
        DailyHelpServiceEntity service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help service not found"));
        service.setCategory(request.category().trim()); service.setName(request.name().trim());
        service.setDescription(request.description() == null ? null : request.description().trim());
        service.setPricingUnit(request.pricingUnit().trim().toUpperCase()); service.setPricePerHour(request.pricePerHour());
        service.setMinHours(request.minHours()); service.setImageUrl(request.imageUrl()); service.setActive(request.active());
        service.setUpdatedAt(LocalDateTime.now());
        return DailyHelpServiceAdminResponse.from(serviceRepository.save(service));
    }

    @Transactional
    public DailyHelpBookingResponse createBooking(DailyHelpBookingRequest request) {
        return createBooking(request, null);
    }

    @Transactional
    public DailyHelpBookingResponse createBooking(DailyHelpBookingRequest request, String e2eRunId) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Daily Help booking details are required");
        }
        DailyHelpServiceEntity service = serviceRepository.findById(request.serviceId())
                .filter(s -> Integer.valueOf(1).equals(s.getActive()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help service not found"));

        if (request.requestedHours() == null
                || request.requestedHours().compareTo(BigDecimal.valueOf(service.getMinHours())) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Selected duration is below the minimum hours for this service");
        }
        BigDecimal requestedMinutesValue = request.requestedHours().multiply(BigDecimal.valueOf(60));
        if (requestedMinutesValue.remainder(BigDecimal.valueOf(15)).compareTo(BigDecimal.ZERO) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Booking duration must use 15-minute increments");
        }
        if (request.slotId() == null || request.slotId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please select an available maid slot");
        }

        DailyHelpProfessionalSlotEntity slot = slotRepository.findLockedBySlotId(request.slotId().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Selected Daily Help availability window was not found"));

        if (!"AVAILABLE".equals(slot.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "This availability window is no longer active. Please choose another.");
        }
        // Lock the professional row, not the availability window: multiple buyers may
        // book different non-overlapping intervals inside the same window.
        DailyHelpProfessionalEntity professional = professionalRepository.findLockedByProfessionalId(
                        slot.getProfessional().getProfessionalId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional not found"));
        if (!Integer.valueOf(1).equals(professional.getVerified())
                || !"AVAILABLE".equalsIgnoreCase(professional.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Selected Daily Help professional is not currently available");
        }
        if (request.locality() != null && !request.locality().isBlank()
                && professional.getCurrentLocality() != null
                && !professional.getCurrentLocality().equalsIgnoreCase(request.locality().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Selected professional is not available in your locality");
        }

        LocalDateTime windowStart = slot.getSlotDate().atTime(slot.getStartTime());
        LocalDateTime windowEnd = slot.getSlotDate().atTime(slot.getEndTime());
        LocalDateTime bookingStart = request.scheduledStart();
        long requestedMinutes = requestedMinutesValue.longValueExact();
        LocalDateTime bookingEnd = bookingStart.plusMinutes(requestedMinutes);
        if (!bookingStart.toLocalDate().equals(slot.getSlotDate())
                || bookingStart.isBefore(windowStart) || bookingEnd.isAfter(windowEnd)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected time and duration must fit within the helper's availability window");
        }
        if (bookingStart.isBefore(LocalDateTime.now(ZoneId.of("Asia/Kolkata")))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected time has already started. Please choose a future time.");
        }
        if (bookingStart.getMinute() % 15 != 0 || bookingStart.getSecond() != 0 || bookingStart.getNano() != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Booking start time must be in 15-minute increments");
        }

        // The admin-managed turnaround buffer is applied on both sides of existing
        // bookings. The professional-row lock serializes this check for the helper.
        int turnaroundBufferMinutes = getTurnaroundBufferMinutes();
        LocalDateTime dayStart = slot.getSlotDate().atStartOfDay();
        LocalDateTime nextDayStart = dayStart.plusDays(1);
        boolean conflict = bookingRepository
                .findByProfessionalProfessionalIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                        professional.getProfessionalId(), dayStart, nextDayStart)
                .stream()
                .filter(existing -> List.of("PROFESSIONAL_ASSIGNED", "ARRIVING", "READY_TO_START", "IN_PROGRESS")
                        .contains(existing.getStatus()))
                .anyMatch(existing -> {
                    LocalDateTime existingEnd = existing.getScheduledStart().plusMinutes(
                            existing.getRequestedHours().multiply(BigDecimal.valueOf(60)).longValue());
                    return bookingStart.isBefore(existingEnd.plusMinutes(turnaroundBufferMinutes))
                            && bookingEnd.plusMinutes(turnaroundBufferMinutes).isAfter(existing.getScheduledStart());
                });
        if (conflict) {
            throw new ApiException(HttpStatus.CONFLICT, "That time is no longer available. Please select another start time.");
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        DailyHelpBookingEntity booking = DailyHelpBookingEntity.builder()
                .bookingId("DH-KUR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .service(service)
                .professional(professional)
                .buyerName(request.buyerName().trim())
                .buyerPhone(request.buyerPhone().trim())
                .address(request.address().trim())
                .locality(request.locality() == null ? professional.getCurrentLocality() : request.locality().trim())
                .scheduledStart(bookingStart)
                .requestedHours(request.requestedHours())
                .hourlyRate(service.getPricePerHour())
                .estimatedTotal(service.getPricePerHour().multiply(request.requestedHours()))
                .status("PROFESSIONAL_ASSIGNED")
                .startOtp(otpGenerator.generate())
                .completionOtp(otpGenerator.generate())
                .completionOtpAttempts(0)
                .otpExpiresAt(now.plusMinutes(15))
                .otpAttempts(0)
                .e2eRunId(e2eRunId)
                .createdAt(now)
                .updatedAt(now)
                .build();

        DailyHelpBookingEntity saved = bookingRepository.save(booking);
        return DailyHelpBookingResponse.from(saved, shouldExposeOtp(saved));
    }

    @Transactional(readOnly = true)
    public List<DailyHelpSlotResponse> getAvailableSlots(LocalDate date, String locality, BigDecimal requestedHours) {
        return schedulingService.getAvailableSlots(date, locality, requestedHours);
    }

    @Transactional(readOnly = true)
    public List<DailyHelpSlotResponse> getProfessionalSlots(String professionalId, LocalDate date) {
        return schedulingService.getProfessionalSlots(professionalId, date);
    }

    @Transactional
    public DailyHelpSlotResponse createProfessionalSlot(String professionalId, DailyHelpSlotRequest request) {
        return schedulingService.createProfessionalSlot(professionalId, request);
    }

    @Transactional
    public DailyHelpSlotResponse cancelProfessionalSlot(String professionalId, String slotId) {
        return schedulingService.cancelProfessionalSlot(professionalId, slotId);
    }

    @Transactional(readOnly = true)
    public DailyHelpBookingResponse getLatestBooking(String buyerPhone) {
        return bookingRepository.findFirstByBuyerPhoneOrderByCreatedAtDesc(buyerPhone.trim())
                .map(b -> DailyHelpBookingResponse.from(b, shouldExposeOtp(b)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<DailyHelpBookingResponse> getBookingsForBuyer(String buyerPhone) {
        return bookingRepository.findByBuyerPhoneOrderByScheduledStartDesc(buyerPhone.trim())
                .stream()
                .map(b -> DailyHelpBookingResponse.from(b, shouldExposeOtp(b)))
                .toList();
    }

    @Transactional(readOnly = true)
    public DailyHelpBookingResponse getBookingForUser(String bookingId, com.kuraliupdates.bazaar.entity.UserEntity user) {
        DailyHelpBookingEntity booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        // Buyer ownership is established by the authenticated identity, not the
        // account's primary role. A buyer session may belong to an ADMIN/SELLER
        // primary account with multiple marketplace profiles.
        boolean buyerOwns = PhoneIdentityMatcher.matches(user.getPhone(), booking.getBuyerPhone());
        // Daily Help is a secondary profile on an existing marketplace account;
        // UserEntity roles do not include PROFESSIONAL. Resolve provider ownership
        // through the phone verified at professional registration, independent of
        // the account's primary marketplace role.
        boolean professionalOwns = booking.getProfessional() != null
                && PhoneIdentityMatcher.matches(user.getPhone(), booking.getProfessional().getPhone());
        if (!buyerOwns && !professionalOwns) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not have access to this Daily Help booking");
        }
        return DailyHelpBookingResponse.from(booking, buyerOwns && shouldExposeOtp(booking));
    }

    @Transactional
    public DailyHelpBookingResponse cancelBookingForBuyer(String bookingId, com.kuraliupdates.bazaar.entity.UserEntity user) {
        if (user == null || user.getPhone() == null || user.getPhone().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer account is required");
        }
        DailyHelpBookingEntity booking = bookingRepository.findLockedByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        if (!PhoneIdentityMatcher.matches(user.getPhone(), booking.getBuyerPhone())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only cancel your own Daily Help booking");
        }
        String current = booking.getStatus() == null ? "" : booking.getStatus().trim().toUpperCase(java.util.Locale.ROOT);
        boolean cancellable = List.of("PROFESSIONAL_ASSIGNED", "ARRIVING", "READY_TO_START").contains(current)
                && booking.getServiceStartedAt() == null && booking.getOtpVerifiedAt() == null
                && booking.getScheduledStart() != null && booking.getScheduledStart().isAfter(LocalDateTime.now());
        if (!cancellable) {
            throw new ApiException(HttpStatus.CONFLICT, "This booking can no longer be cancelled. Contact support if you need help.");
        }
        booking.setStatus("CANCELLED_BY_BUYER");
        booking.setStartOtp(null);
        booking.setOtpExpiresAt(null);
        booking.setUpdatedAt(LocalDateTime.now());
        return DailyHelpBookingResponse.from(bookingRepository.save(booking), false);
    }

    @Transactional(readOnly = true)
    public DailyHelpBookingResponse getBooking(String bookingId) {
        DailyHelpBookingEntity booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        return DailyHelpBookingResponse.from(booking, shouldExposeOtp(booking));
    }

    @Transactional
    public DailyHelpBookingResponse updateStatus(String bookingId, String professionalId, String status) {
        // Serialize lifecycle transitions with OTP verification/completion. A read-then-write
        // sequence without a row lock could otherwise move a completed booking backwards.
        DailyHelpBookingEntity booking = bookingRepository.findLockedByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        if (booking.getProfessional() == null || !booking.getProfessional().getProfessionalId().equals(professionalId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Professional is not assigned to this booking");
        }

        String nextStatus = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        String currentStatus = booking.getStatus() == null ? "" : booking.getStatus().trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of("ARRIVING", "READY_TO_START").contains(nextStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported Daily Help status");
        }

        // Permit retries of the current state, but only allow forward movement:
        // PROFESSIONAL_ASSIGNED -> ARRIVING -> READY_TO_START.
        if (currentStatus.equals(nextStatus)) {
            return DailyHelpBookingResponse.from(booking, false);
        }
        boolean validTransition = ("PROFESSIONAL_ASSIGNED".equals(currentStatus) && "ARRIVING".equals(nextStatus))
                || ("ARRIVING".equals(currentStatus) && "READY_TO_START".equals(nextStatus));
        if (!validTransition) {
            throw new ApiException(HttpStatus.CONFLICT, "Daily Help booking cannot move from "
                    + currentStatus + " to " + nextStatus);
        }

        booking.setStatus(nextStatus);
        booking.setUpdatedAt(LocalDateTime.now());
        // The start OTP is a buyer-held consent code. Never return it to the
        // professional from a status mutation response.
        return DailyHelpBookingResponse.from(bookingRepository.save(booking), false);
    }

    // Invalid OTP attempts must commit even though the request returns an error.
    @Transactional(noRollbackFor = ApiException.class)
    public DailyHelpBookingResponse startBooking(String bookingId, DailyHelpStartRequest request) {
        if (request == null || request.professionalId() == null || request.professionalId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Professional identity is required");
        }
        if (request.otp() == null || !request.otp().matches("\\d{4}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Service start OTP must be 4 digits");
        }
        DailyHelpBookingEntity booking = bookingRepository.findLockedByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));

        if (booking.getProfessional() == null ||
                !booking.getProfessional().getProfessionalId().equals(request.professionalId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Professional is not assigned to this booking");
        }
        if ("IN_PROGRESS".equals(booking.getStatus())) {
            return DailyHelpBookingResponse.from(booking, false);
        }
        if (booking.getOtpVerifiedAt() != null || booking.getStartOtp() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Service start OTP has already been used");
        }
        // Oracle TIMESTAMP(6) stores microseconds; normalize before returning the first response
        // so an idempotent replay reads back the exact same persisted timestamp.
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        if (booking.getOtpExpiresAt() == null || now.isAfter(booking.getOtpExpiresAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Service start OTP has expired");
        }
        int attempts = booking.getOtpAttempts() == null ? 0 : booking.getOtpAttempts();
        if (attempts >= 5) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many invalid OTP attempts");
        }
        if (!request.otp().trim().equals(booking.getStartOtp())) {
            booking.setOtpAttempts(attempts + 1);
            booking.setUpdatedAt(now);
            bookingRepository.save(booking);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid service start OTP");
        }
        if (!List.of("PROFESSIONAL_ASSIGNED", "ARRIVING", "READY_TO_START").contains(booking.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Booking is not ready to start");
        }

        booking.setOtpVerifiedAt(now);
        booking.setStartOtp(null);
        booking.setOtpExpiresAt(null);
        booking.setServiceStartedAt(now);
        booking.setStatus("IN_PROGRESS");
        booking.setUpdatedAt(now);
        DailyHelpBookingEntity saved = bookingRepository.save(booking);
        return DailyHelpBookingResponse.from(saved, false);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public DailyHelpBookingResponse completeBooking(String bookingId, DailyHelpCompleteRequest request) {
        if (request == null || request.professionalId() == null || request.professionalId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Professional identity is required");
        }
        DailyHelpBookingEntity booking = bookingRepository.findLockedByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        if (booking.getProfessional() == null || !booking.getProfessional().getProfessionalId().equals(request.professionalId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Professional is not assigned to this booking");
        }
        if (!"IN_PROGRESS".equals(booking.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Booking is not in progress");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        String otp = request.otp() == null ? "" : request.otp().trim();
        String reason = request.overrideReason() == null ? "" : request.overrideReason().trim();
        if (!otp.isBlank()) {
            if (!otp.matches("\\d{4}")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Completion OTP must be 4 digits");
            }
            int attempts = booking.getCompletionOtpAttempts() == null ? 0 : booking.getCompletionOtpAttempts();
            if (attempts >= 5) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many invalid completion OTP attempts");
            }
            if (booking.getCompletionOtp() == null || !otp.equals(booking.getCompletionOtp())) {
                booking.setCompletionOtpAttempts(attempts + 1);
                booking.setUpdatedAt(now);
                bookingRepository.save(booking);
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid customer completion OTP");
            }
            booking.setCompletionOtpVerifiedAt(now);
            booking.setCompletionOtp(null);
        } else {
            if (reason.length() < 10) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a reason of at least 10 characters when overriding the customer OTP");
            }
            if (reason.length() > 1000) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Override reason cannot exceed 1000 characters");
            }
            booking.setCompletionOverrideReason(reason);
            booking.setCompletionOverrideBy(request.professionalId());
            booking.setCompletionOverrideAt(now);
            booking.setCompletionOtp(null);
        }
        booking.setServiceCompletedAt(now);
        booking.setStatus("COMPLETED");
        booking.setUpdatedAt(now);
        return DailyHelpBookingResponse.from(bookingRepository.save(booking), false);
    }
    @Transactional
    public DailyHelpProfessionalResponse registerProfessional(String userId, DailyHelpProfessionalRegistrationRequest request) {
        if (userId == null || userId.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Professional registration requires an authenticated account");
        }
        String phone = request.phone().trim().replaceAll("\\D", "");
        Optional<DailyHelpProfessionalEntity> existing = professionalRepository.findByUserId(userId);
        if (existing.isEmpty() && professionalRepository.findByPhone(phone).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Phone is already associated with another professional profile");
        }
        if (existing.isPresent()) {
            DailyHelpProfessionalEntity professional = existing.get();
            professional.setFullName(request.name().trim());
            professional.setCurrentLocality(request.locality().trim());
            professional.setWardNumber(request.wardNumber().trim());
            professional.setUpdatedAt(LocalDateTime.now());
            return DailyHelpProfessionalResponse.from(professionalRepository.save(professional));
        }
        LocalDateTime now = LocalDateTime.now();
        DailyHelpProfessionalEntity professional = DailyHelpProfessionalEntity.builder()
                .professionalId("DHP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .userId(userId)
                .fullName(request.name().trim())
                .phone(phone)
                .rating(BigDecimal.ZERO)
                .reviewCount(0)
                .currentLocality(request.locality().trim())
                .wardNumber(request.wardNumber().trim())
                .status("OFFLINE")
                .verified(0)
                .registeredAt(now)
                .updatedAt(now)
                .build();
        return DailyHelpProfessionalResponse.from(professionalRepository.save(professional));
    }

    @Transactional(readOnly = true)
    public List<DailyHelpProfessionalResponse> getAllProfessionalsForAdmin() {
        return professionalRepository.findAll().stream()
                .map(DailyHelpProfessionalResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DailyHelpProfessionalResponse getProfessionalByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Authenticated account is required");
        }
        return professionalRepository.findByUserId(userId)
                .map(DailyHelpProfessionalResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional profile not found"));
    }

    @Transactional
    public DailyHelpProfessionalResponse updateProfessionalVerification(String professionalId, boolean verified) {
        DailyHelpProfessionalEntity professional = getProfessionalEntity(professionalId);
        professional.setVerified(verified ? 1 : 0);
        // Unverified professionals must never remain bookable after an admin revokes approval.
        if (!verified) {
            professional.setStatus("OFFLINE");
        }
        professional.setUpdatedAt(LocalDateTime.now());
        return DailyHelpProfessionalResponse.from(professionalRepository.save(professional));
    }

    @Transactional
    public DailyHelpProfessionalResponse updateProfessionalAvailability(
            String professionalId, DailyHelpProfessionalAvailabilityRequest request) {
        DailyHelpProfessionalEntity professional = getProfessionalEntity(professionalId);
        String status = request.status().trim().toUpperCase(java.util.Locale.ROOT);
        // Keep the legacy mobile provider alias at the boundary; OFFLINE remains the canonical stored state.
        if ("UNAVAILABLE".equals(status)) status = "OFFLINE";
        if (!List.of("AVAILABLE", "OFFLINE").contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Availability must be AVAILABLE or OFFLINE");
        }
        if ("AVAILABLE".equals(status) && !Integer.valueOf(1).equals(professional.getVerified())) {
            throw new ApiException(HttpStatus.CONFLICT, "Daily Help professional must be verified before becoming available");
        }
        if (request.locality() != null && !request.locality().isBlank()) {
            professional.setCurrentLocality(request.locality().trim());
        }
        professional.setStatus(status);
        professional.setUpdatedAt(LocalDateTime.now());
        return DailyHelpProfessionalResponse.from(professionalRepository.save(professional));
    }

    @Transactional(readOnly = true)
    public List<DailyHelpAvailableJobResponse> getAvailableJobs(String professionalId) {
        DailyHelpProfessionalEntity professional = getProfessionalEntity(professionalId);
        if (!"AVAILABLE".equals(professional.getStatus())) {
            return List.of();
        }
        return bookingRepository
                .findByStatusAndLocalityIgnoreCaseAndProfessionalIsNullOrderByScheduledStartAsc(
                        "SEARCHING", professional.getCurrentLocality())
                .stream()
                .map(DailyHelpAvailableJobResponse::from)
                .toList();
    }

    @Transactional
    public DailyHelpBookingResponse acceptJob(String professionalId, String bookingId) {
        DailyHelpProfessionalEntity professional = getProfessionalEntity(professionalId);
        if (!"AVAILABLE".equals(professional.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Set yourself as available before accepting a job");
        }

        DailyHelpBookingEntity booking = bookingRepository.findLockedByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help booking not found"));
        if (!"SEARCHING".equals(booking.getStatus()) || booking.getProfessional() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "This Daily Help job has already been assigned");
        }
        if (!professional.getCurrentLocality().equalsIgnoreCase(booking.getLocality())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Job is outside your current service locality");
        }

        booking.setProfessional(professional);
        booking.setStatus("PROFESSIONAL_ASSIGNED");
        booking.setUpdatedAt(LocalDateTime.now());
        return DailyHelpBookingResponse.from(bookingRepository.save(booking), false);
    }

    @Transactional(readOnly = true)
    public List<DailyHelpBookingResponse> getProfessionalJobs(String professionalId) {
        getProfessionalEntity(professionalId);
        return bookingRepository.findByProfessionalProfessionalIdOrderByScheduledStartDesc(professionalId)
                .stream()
                .map(b -> DailyHelpBookingResponse.from(b, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public DailyHelpProfessionalEarningsResponse getProfessionalEarnings(String professionalId) {
        getProfessionalEntity(professionalId);
        List<DailyHelpBookingEntity> completed = bookingRepository
                .findByProfessionalProfessionalIdAndStatusOrderByScheduledStartDesc(professionalId, "COMPLETED");
        BigDecimal lifetime = completed.stream()
                .map(DailyHelpBookingEntity::getEstimatedTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDateTime startOfDay = LocalDateTime.now().toLocalDate().atStartOfDay();
        BigDecimal today = completed.stream()
                .filter(b -> b.getServiceCompletedAt() != null && !b.getServiceCompletedAt().isBefore(startOfDay))
                .map(DailyHelpBookingEntity::getEstimatedTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DailyHelpProfessionalEarningsResponse(today, lifetime, completed.size());
    }

    private DailyHelpProfessionalEntity getProfessionalEntity(String professionalId) {
        return professionalRepository.findById(professionalId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Daily Help professional not found"));
    }

    private boolean shouldExposeOtp(DailyHelpBookingEntity booking) {
        return "ARRIVING".equals(booking.getStatus()) || "READY_TO_START".equals(booking.getStatus()) || "IN_PROGRESS".equals(booking.getStatus());
    }


}
