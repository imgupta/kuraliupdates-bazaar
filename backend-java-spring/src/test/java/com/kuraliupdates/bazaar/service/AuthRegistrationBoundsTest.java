package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.auth.VerifyOtpRequest;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthRegistrationBoundsTest {
    @Mock UserRepository userRepository;
    @Mock UserSessionRepository sessionRepository;
    @Mock SellerRepository sellerRepository;
    @Mock DeliveryAgentRepository deliveryAgentRepository;
    @Mock DailyHelpProfessionalRepository dailyHelpProfessionalRepository;
    @Mock OtpService otpService;
    @Mock SellerRegistrationOtpConfigService registrationOtpConfig;
    @InjectMocks AuthService authService;

    @Test
    void rejectsOverlongNameBeforeOtpOrPersistence() {
        VerifyOtpRequest request = registration("N".repeat(151));
        var error = assertThrows(ApiException.class, () -> authService.verifyOtp(request));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertTrue(error.getMessage().contains("150"));
        assertNoWritesOrOtp();
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsOverlongPartnerWardBeforeOtpOrPersistence() {
        for (String role : new String[]{"DELIVERY", "PROFESSIONAL"}) {
            VerifyOtpRequest request = registration("Partner");
            when(request.role()).thenReturn(role);
            when(request.wardNumber()).thenReturn("W".repeat(31));
            var error = assertThrows(ApiException.class, () -> authService.verifyOtp(request));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
            assertTrue(error.getMessage().contains("30"));
        }
        VerifyOtpRequest seller = registration("Merchant");
        when(seller.role()).thenReturn("SELLER");
        when(seller.wardNumber()).thenReturn("W".repeat(41));
        var error = assertThrows(ApiException.class, () -> authService.verifyOtp(seller));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertTrue(error.getMessage().contains("40"));
        assertNoWritesOrOtp();
        verifyNoInteractions(userRepository, registrationOtpConfig);
    }

    @Test
    void trimmedBoundaryPassesLengthChecksBeforeNormalOtpPolicy() {
        VerifyOtpRequest request = registration(" " + "N".repeat(150) + " ");
        when(request.role()).thenReturn("DELIVERY");
        when(request.wardNumber()).thenReturn(" " + "W".repeat(30) + " ");
        // Prove validation reaches the existing policy without issuing/verifying an OTP.
        doReturn(Map.of("emailOtpEnabled", false, "mobileOtpEnabled", false)).when(registrationOtpConfig).get();
        var error = assertThrows(ApiException.class, () -> authService.verifyOtp(request));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatus());
        verify(registrationOtpConfig).get();
        assertNoWritesOrOtp();
    }

    private VerifyOtpRequest registration(String name) {
        VerifyOtpRequest request = mock(VerifyOtpRequest.class);
        when(request.mode()).thenReturn("REGISTER");
        when(request.email()).thenReturn("fixture@example.com");
        when(request.phone()).thenReturn("9876543210");
        when(request.name()).thenReturn(name);
        return request;
    }

    private void assertNoWritesOrOtp() {
        verifyNoInteractions(otpService, sessionRepository, sellerRepository,
                deliveryAgentRepository, dailyHelpProfessionalRepository);
        verify(userRepository, never()).save(any());
    }
}
