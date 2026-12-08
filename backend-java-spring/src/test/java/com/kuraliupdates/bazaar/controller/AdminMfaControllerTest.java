package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminMfaService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminMfaControllerTest {
    private final AdminMfaService service = mock(AdminMfaService.class);
    private final AdminMfaController controller = new AdminMfaController(service);

    private UserEntity admin() {
        return UserEntity.builder().userId("admin-1").email("admin@example.test").role("ADMIN").build();
    }

    private UsernamePasswordAuthenticationToken authentication(UserEntity user) {
        return new UsernamePasswordAuthenticationToken(user, "session-token",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void statusReturnsMfaAndStepUpFlagsWithSafeCorrelationId() {
        UserEntity user = admin();
        when(service.status("admin-1", "session-token", "cookie-token"))
                .thenReturn(new AdminMfaService.Status(true, true));

        var response = controller.status(user, authentication(user), "cookie-token", "corr-12345678");

        assertEquals(200, response.getStatusCode().value());
        assertEquals("corr-12345678", response.getHeaders().getFirst("X-Correlation-ID"));
        assertEquals(true, response.getBody().get("enabled"));
        assertEquals(true, response.getBody().get("stepUpValid"));
        verify(service).status("admin-1", "session-token", "cookie-token");
    }

    @Test
    void statusRejectsMissingAuthenticatedPrincipal() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> controller.status(null, null, null, null));
        verifyNoInteractions(service);
    }

    @Test
    void enrollmentReturnsSetupMaterialFromService() {
        UserEntity user = admin();
        var enrollment = new AdminMfaService.Enrollment("secret-value", "otpauth://totp/test");
        when(service.beginEnrollment("admin-1", "admin@example.test")).thenReturn(enrollment);

        var response = controller.beginEnrollment(user);

        assertSame(enrollment, response.getBody());
        verify(service).beginEnrollment("admin-1", "admin@example.test");
    }

    @Test
    void confirmReturnsOneTimeRecoveryCodesAndSecureHttpOnlyStepUpCookie() {
        UserEntity user = admin();
        when(service.confirmEnrollment("admin-1", "session-token", "123456"))
                .thenReturn(new AdminMfaService.Confirmation(List.of("AAAA-BBBB", "CCCC-DDDD"), "step-up-token"));

        var response = controller.confirmEnrollment(user, authentication(user),
                new AdminMfaController.CodeRequest("123456"));

        assertEquals(List.of("AAAA-BBBB", "CCCC-DDDD"), response.getBody().get("recoveryCodes"));
        assertEquals(Boolean.TRUE, response.getBody().get("success"));
        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie);
        assertTrue(cookie.contains(AdminMfaController.STEP_UP_COOKIE + "=step-up-token"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Path=/"));
        assertTrue(cookie.contains("Max-Age=600"));
        verify(service).confirmEnrollment("admin-1", "session-token", "123456");
    }

    @Test
    void verifyCreatesFreshStepUpCookieForCurrentAdminSession() {
        UserEntity user = admin();
        when(service.verifyStepUp("admin-1", "session-token", "654321")).thenReturn("fresh-step-up");

        var response = controller.verifyStepUp(user, authentication(user),
                new AdminMfaController.CodeRequest("654321"));

        assertEquals(true, response.getBody().get("success"));
        assertEquals("Administrator verification complete", response.getBody().get("message"));
        assertTrue(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("fresh-step-up"));
        verify(service).verifyStepUp("admin-1", "session-token", "654321");
    }

    @Test
    void missingSessionCredentialCannotConfirmEnrollment() {
        UserEntity user = admin();
        var authentication = new UsernamePasswordAuthenticationToken(user, null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> controller.confirmEnrollment(user, authentication,
                        new AdminMfaController.CodeRequest("123456")));
        verifyNoInteractions(service);
    }
}
