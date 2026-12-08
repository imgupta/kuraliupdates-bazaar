package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.auth.ProfileUpdateRequest;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.entity.UserSessionEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.UserRepository;
import com.kuraliupdates.bazaar.repository.UserSessionRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceProfileUpdateTest {
    @Mock private UserRepository userRepository;
    @Mock private UserSessionRepository sessionRepository;
    @Mock private SellerRepository sellerRepository;
    @Mock private DeliveryAgentRepository deliveryAgentRepository;
    @Mock private DailyHelpProfessionalRepository professionalRepository;
    @Mock private OtpService otpService;
    @Mock private BuyerAddressService addressService;
    @Mock private SellerServiceAreaService sellerServiceAreaService;
    @Mock private SellerOnboardingLeadService sellerOnboardingLeadService;
    @Mock private SellerRegistrationOtpConfigService registrationOtpConfig;
    @InjectMocks private AuthService authService;

    private UserEntity user() {
        return UserEntity.builder().userId("user-1").name("Original")
                .email("owner@example.test").phone("9876500000").role("BUYER").build();
    }

    private UserSessionEntity activeSession(String token) {
        LocalDateTime now = LocalDateTime.now();
        return UserSessionEntity.builder().sessionToken(AuthService.hashSessionToken(token))
                .userId("user-1").activeRole("BUYER")
                .expiresAt(now.plusMinutes(20)).absoluteExpiresAt(now.plusHours(8)).build();
    }

    private void stubActiveUser(String token, UserEntity user) {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken(token)))
                .thenReturn(Optional.of(activeSession(token)));
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    }

    @Test
    void profileUpdatePersistsOnlyFieldsResolvedFromTheActiveSession() {
        UserEntity user = user();
        stubActiveUser("session-token", user);
        when(addressService.findByUserId("user-1")).thenReturn(List.of());
        when(userRepository.findByPhone("9876511111")).thenReturn(Optional.empty());

        var result = authService.updateCurrentUser("session-token",
                new ProfileUpdateRequest("Updated Name", "9876511111", "Kurali", "Street",
                        "Line 1", "Near park", "Formatted address", "place-123", 30.83, 76.57));

        assertEquals("Updated Name", result.name());
        assertEquals("9876511111", result.phone());
        assertEquals("Kurali", result.locality());
        assertEquals("Street", result.address());
        assertEquals("Line 1", result.addressLine1());
        assertEquals("Near park", result.landmark());
        assertEquals("Formatted address", result.formattedAddress());
        assertEquals("place-123", result.placeId());
        verify(userRepository).save(user);
    }

    @Test
    void profileUpdateRejectsPhoneAlreadyOwnedByAnotherAccountWithoutSaving() {
        UserEntity user = user();
        UserEntity other = UserEntity.builder().userId("user-2").phone("9876511111").build();
        stubActiveUser("session-token", user);
        when(userRepository.findByPhone("9876511111")).thenReturn(Optional.of(other));

        ApiException error = assertThrows(ApiException.class, () -> authService.updateCurrentUser(
                "session-token", new ProfileUpdateRequest(null, "9876511111", null,
                        null, null, null, null, null, null, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(userRepository, never()).save(any());
    }

    @Test
    void profileUpdateRequiresAnActiveNonExpiredSession() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("expired")))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> authService.updateCurrentUser(
                "expired", new ProfileUpdateRequest("Updated", null, null,
                        null, null, null, null, null, null, null)));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(userRepository, addressService);
    }

    @Test
    void profileUpdateDtoEnforcesAllPersistedFieldLengthAndPhoneBounds() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ProfileUpdateRequest invalid = new ProfileUpdateRequest(
                "x".repeat(151), "123", "x".repeat(151), "x".repeat(501),
                "x".repeat(301), "x".repeat(201), "x".repeat(501), "x".repeat(256),
                null, null);

        assertEquals(8, validator.validate(invalid).size());
    }
}
