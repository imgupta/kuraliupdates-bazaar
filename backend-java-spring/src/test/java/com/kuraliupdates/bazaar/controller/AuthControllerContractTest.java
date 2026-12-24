package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.auth.ProfileUpdateRequest;
import com.kuraliupdates.bazaar.dto.auth.SendOtpRequest;
import com.kuraliupdates.bazaar.dto.auth.UserResponse;
import com.kuraliupdates.bazaar.dto.auth.VerifyOtpRequest;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.config.SessionAuthenticationFilter;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.BuyerAddressService;
import com.kuraliupdates.bazaar.service.PortalHandoffService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthControllerContractTest {
    private final AuthService auth = mock(AuthService.class);
    private final BuyerAddressService addresses = mock(BuyerAddressService.class);
    private final PortalHandoffService handoffs = mock(PortalHandoffService.class);
    private final AuthController controller = new AuthController(auth, addresses, handoffs);

    private MockHttpServletRequest browserRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ORIGIN, "https://kuraliupdates.com");
        return request;
    }

    private UserResponse user() {
        UserResponse user = mock(UserResponse.class);
        when(user.addresses()).thenReturn(List.of());
        return user;
    }

    @Test
    void sendOtpReturnsMaskedIdentifierAndConfiguredExpiryAndCooldown() {
        when(auth.sendOtp("owner@example.test", "EMAIL", "LOGIN"))
                .thenReturn(new AuthService.OtpSendResult("o***@example.test", "EMAIL", 600, 60));

        var response = controller.sendOtp(new SendOtpRequest("owner@example.test", "EMAIL", "LOGIN"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("o***@example.test", response.getBody().get("identifier"));
        assertEquals(600, response.getBody().get("expiresInSeconds"));
        assertEquals(60, response.getBody().get("resendAfterSeconds"));
        verify(auth).sendOtp("owner@example.test", "EMAIL", "LOGIN");
    }

    @Test
    void registrationCheckRejectsMissingBodyAndDelegatesNormalizedIdentityFields() {
        ApiException error = assertThrows(ApiException.class, () -> controller.registrationCheck(null));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());

        when(auth.registrationCheck("owner@example.test", "9876500000", "SELLER"))
                .thenReturn(Map.of("success", true, "available", true));
        assertEquals(Boolean.TRUE, controller.registrationCheck(Map.of(
                "email", "owner@example.test", "phone", "9876500000", "role", "SELLER"))
                .getBody().get("available"));
        verify(auth).registrationCheck("owner@example.test", "9876500000", "SELLER");
    }

    @Test
    void csrfBootstrapReturnsSuccessfulBootstrapProjection() {
        assertEquals(Boolean.TRUE, controller.csrfBootstrap().getBody().get("success"));
    }

    @Test
    void browserOtpVerificationSetsHttpOnlySessionCookieAndDoesNotEchoBearerToken() {
        VerifyOtpRequest request = mock(VerifyOtpRequest.class);
        when(request.mode()).thenReturn("LOGIN");
        UserResponse user = user();
        when(auth.verifyOtp(request, true)).thenReturn(new AuthService.AuthResult(
                "session-secret", user, "Welcome"));

        var response = controller.verifyOtp(request, browserRequest());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(response.getBody().containsKey("token"));
        assertEquals(Boolean.TRUE, response.getBody().get("authenticated"));
        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains(SessionAuthenticationFilter.SESSION_COOKIE + "=session-secret"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Path=/"));
        assertTrue(cookie.contains("Max-Age=1800"));
        verify(auth).verifyOtp(request, true);
    }

    @Test
    void nonFirstPartyOtpVerificationRetainsBearerCompatibility() {
        VerifyOtpRequest request = mock(VerifyOtpRequest.class);
        when(request.mode()).thenReturn("LOGIN");
        UserResponse user = user();
        when(auth.verifyOtp(request, false)).thenReturn(new AuthService.AuthResult(
                "legacy-session", user, "Welcome"));
        MockHttpServletRequest requestContext = new MockHttpServletRequest();
        requestContext.addHeader(HttpHeaders.ORIGIN, "https://untrusted.example");

        var response = controller.verifyOtp(request, requestContext);

        assertEquals("legacy-session", response.getBody().get("token"));
        verify(auth).verifyOtp(request, false);
    }

    @Test
    void refreshRotatesSessionAndKeepsBrowserTokenInsideHttpOnlyCookie() {
        UserResponse user = user();
        when(auth.refreshSession("old-session")).thenReturn("new-session");
        when(auth.currentUser("new-session")).thenReturn(user);

        var response = controller.refreshSession("Bearer old-session", browserRequest());

        assertEquals(Boolean.TRUE, response.getBody().get("authenticated"));
        assertFalse(response.getBody().containsKey("token"));
        assertTrue(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)
                .contains(SessionAuthenticationFilter.SESSION_COOKIE + "=new-session"));
        verify(auth).refreshSession("old-session");
        verify(auth).currentUser("new-session");
    }

    @Test
    void rolesAndOnboardingStatusAreResolvedFromAuthenticatedSession() {
        when(auth.registeredRoles("active-session")).thenReturn(List.of("BUYER", "SELLER"));
        when(auth.onboardingStatus("active-session", "SELLER"))
                .thenReturn(new AuthService.OnboardingStatus("SELLER", "APPROVED"));

        assertEquals(List.of("BUYER", "SELLER"), controller.registeredRoles("Bearer active-session")
                .getBody().get("roles"));
        assertEquals("APPROVED", controller.onboardingStatus("Bearer active-session", "SELLER")
                .getBody().get("status"));
        verify(auth).registeredRoles("active-session");
        verify(auth).onboardingStatus("active-session", "SELLER");
    }

    @Test
    void currentUserAndProfileUpdateUseTheProvidedSessionAndDoNotReturnRawToken() {
        UserResponse user = user();
        when(auth.currentUser("active-session")).thenReturn(user);
        when(auth.updateCurrentUser(eq("active-session"), any(ProfileUpdateRequest.class))).thenReturn(user);

        var current = controller.currentUser("Bearer active-session", browserRequest());
        var updated = controller.updateCurrentUser("Bearer active-session",
                new ProfileUpdateRequest("Owner", null, "Kurali", null, null, null, null, null, null, null));

        assertFalse(current.getBody().containsKey("token"));
        assertEquals(Boolean.TRUE, current.getBody().get("authenticated"));
        assertEquals(Boolean.TRUE, updated.getBody().get("authenticated"));
        verify(auth).currentUser("active-session");
        verify(auth).updateCurrentUser(eq("active-session"), any(ProfileUpdateRequest.class));
    }

    @Test
    void logoutRevokesBearerSessionAndClearsSessionAndAdminStepUpCookies() {
        var response = controller.logout("Bearer active-session", Map.of("token", "body-token"));

        assertEquals(Boolean.TRUE, response.getBody().get("success"));
        List<String> cookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertEquals(2, cookies.size());
        assertTrue(cookies.stream().anyMatch(value -> value.contains(SessionAuthenticationFilter.SESSION_COOKIE + "=")
                && value.contains("Max-Age=0") && value.contains("HttpOnly") && value.contains("Secure")));
        assertTrue(cookies.stream().anyMatch(value -> value.contains(AdminMfaController.STEP_UP_COOKIE + "=")
                && value.contains("Max-Age=0") && value.contains("HttpOnly") && value.contains("Secure")));
        verify(auth).logout("active-session");
    }

    @Test
    void logoutCanUseLegacyBodyTokenWhenAuthorizationHeaderIsAbsent() {
        controller.logout(null, Map.of("token", "body-session"));
        verify(auth).logout("body-session");
    }
}
