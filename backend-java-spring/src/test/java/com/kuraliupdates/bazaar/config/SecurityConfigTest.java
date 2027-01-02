package com.kuraliupdates.bazaar.config;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.controller.HealthController;
import com.kuraliupdates.bazaar.controller.AdminMfaController;
import com.kuraliupdates.bazaar.security.AdminMfaFilter;
import org.springframework.security.web.SecurityFilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = HealthController.class)
@Import({SecurityConfig.class, SessionAuthenticationFilter.class, com.kuraliupdates.bazaar.config.SecurityFilterBeans.class, SecurityConfigTest.ProbeController.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterRegistrationBean<SessionAuthenticationFilter> sessionAuthenticationFilterRegistration;

    @Autowired
    private FilterRegistrationBean<com.kuraliupdates.bazaar.security.OtpAbuseProtectionFilter> otpAbuseProtectionFilterRegistration;

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private AuthService authService;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.kuraliupdates.bazaar.service.ApiRateLimitService apiRateLimitService;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.kuraliupdates.bazaar.security.TrustedClientIpResolver trustedClientIpResolver;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.kuraliupdates.bazaar.service.AdminMfaService adminMfaService;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private DataSource dataSource;


    @Test
    void permitsOnlyExplicitPublicEntryPointsWithoutBearerToken() throws Exception {
        mockMvc.perform(get("/health/live")).andExpect(status().isOk());
        mockMvc.perform(get("/buyers/products/search")).andExpect(status().isOk());
        mockMvc.perform(get("/daily-help/services")).andExpect(status().isOk());
        mockMvc.perform(get("/daily-help/availability")).andExpect(status().isOk());
        mockMvc.perform(get("/seller-service-area")).andExpect(status().isOk());
        mockMvc.perform(post("/auth/send-otp")).andExpect(status().isOk());
        mockMvc.perform(post("/seller-registration/leads")).andExpect(status().isCreated());
        mockMvc.perform(post("/analytics/search")).andExpect(status().isAccepted());
    }

    @Test
    void sellerServiceAreaMutationRequiresAdminWithFreshSessionBoundStepUp() throws Exception {
        mockMvc.perform(put("/seller-service-area")).andExpect(status().is4xxClientError());

        when(authService.requireUser("buyer-session"))
                .thenReturn(UserEntity.builder().userId("buyer-1").role("BUYER").build());
        mockMvc.perform(put("/seller-service-area")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isForbidden());

        when(authService.requireUser("admin-session"))
                .thenReturn(UserEntity.builder().userId("admin-1").role("ADMIN").build());
        when(authService.requireSessionRole("admin-session")).thenReturn("ADMIN");
        Cookie session = new Cookie(SessionAuthenticationFilter.SESSION_COOKIE, "admin-session");
        Cookie csrf = new Cookie(SessionAuthenticationFilter.CSRF_COOKIE, "csrf-token");

        // Browser mutations must pass existing CSRF checks as well as session-bound MFA.
        mockMvc.perform(put("/seller-service-area")
                .cookie(session, csrf)
                .header(HttpHeaders.ORIGIN, "https://admin.kuraliupdates.com")
                .header(SessionAuthenticationFilter.CSRF_HEADER, "csrf-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_MFA_REQUIRED"));

        when(adminMfaService.isStepUpValid("admin-1", "admin-session", "fresh-step-up"))
                .thenReturn(true);
        mockMvc.perform(put("/seller-service-area")
                .cookie(session, csrf, new Cookie(AdminMfaController.STEP_UP_COOKIE, "stale-step-up"))
                .header(HttpHeaders.ORIGIN, "https://admin.kuraliupdates.com")
                .header(SessionAuthenticationFilter.CSRF_HEADER, "csrf-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_MFA_REQUIRED"));

        mockMvc.perform(put("/seller-service-area")
                .cookie(session, csrf, new Cookie(AdminMfaController.STEP_UP_COOKIE, "fresh-step-up"))
                .header(HttpHeaders.ORIGIN, "https://admin.kuraliupdates.com")
                .header(SessionAuthenticationFilter.CSRF_HEADER, "csrf-token"))
                .andExpect(status().isOk())
                .andExpect(content().string("admin-updated"));

        verify(adminMfaService).isStepUpValid("admin-1", "admin-session", null);
        verify(adminMfaService).isStepUpValid("admin-1", "admin-session", "stale-step-up");
        verify(adminMfaService).isStepUpValid("admin-1", "admin-session", "fresh-step-up");
    }

    @Test
    void sellerServiceAreaReadRemainsPublicWithoutStepUp() throws Exception {
        mockMvc.perform(get("/seller-service-area"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));
        when(authService.requireUser("admin-session"))
                .thenReturn(UserEntity.builder().userId("admin-1").role("ADMIN").build());
        mockMvc.perform(get("/seller-service-area")
                .cookie(new Cookie(SessionAuthenticationFilter.SESSION_COOKIE, "admin-session")))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));
        verifyNoInteractions(adminMfaService);
    }

    @Test
    void apiDocumentationIsNotPublicAndRequiresAdminWhenExplicitlyEnabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs/test")).andExpect(status().is4xxClientError());

        when(authService.requireUser("admin-session"))
                .thenReturn(UserEntity.builder().userId("admin-1").role("ADMIN").build());
        mockMvc.perform(get("/v3/api-docs/test")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-session"))
                .andExpect(status().isOk())
                .andExpect(content().string("admin-docs"));
    }

    @Test
    void protectsBuyerSellerDeliveryAndUnknownRoutesByDefault() throws Exception {
        mockMvc.perform(get("/auth/me")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/buyers/orders")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/sellers/me")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/delivery/me")).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/delivery/register")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/new/unclassified/route")).andExpect(status().is4xxClientError());
    }

    @Test
    void corsAllowsHeadersUsedByNegotiationAndRunScopedE2eRequests() throws Exception {
        mockMvc.perform(options("/negotiations")
                .header(HttpHeaders.ORIGIN, "https://buyer.kuraliupdates.com")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,x-active-role,x-e2e-run-id,x-e2e-flow-token,x-ku-device-id"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://buyer.kuraliupdates.com"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("x-active-role"),
                                org.hamcrest.Matchers.containsString("x-e2e-run-id"),
                                org.hamcrest.Matchers.containsString("x-ku-device-id"))));
    }

    @Test
    void adminRouteRejectsAuthenticatedNonAdminRole() throws Exception {
        when(authService.requireUser("buyer-session"))
                .thenReturn(UserEntity.builder().userId("buyer-1").role("BUYER").build());

        mockMvc.perform(get("/admin/diagnostics")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isForbidden());
    }


    @Test
    void e2eSessionRoleOverridesMutablePrimaryAdminRoleForThatSessionOnly() throws Exception {
        when(authService.requireUser("seller-session"))
                .thenReturn(UserEntity.builder().userId("shared-admin-seller").role("ADMIN").build());
        when(authService.requireSessionRole("seller-session")).thenReturn("SELLER");

        mockMvc.perform(get("/admin/diagnostics")
                .header(HttpHeaders.AUTHORIZATION, "Bearer seller-session"))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectedAuthRouteAcceptsAnActiveBearerSession() throws Exception {
        when(authService.requireUser("buyer-session"))
                .thenReturn(UserEntity.builder().userId("buyer-1").role("BUYER").build());

        mockMvc.perform(get("/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isOk())
                .andExpect(content().string("protected"));
    }

    @Test
    void emitsReportOnlyCspAndRestrictiveBrowserFeaturePolicy() throws Exception {
        mockMvc.perform(get("/health/live"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy-Report-Only",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("default-src 'self'"),
                                org.hamcrest.Matchers.containsString("object-src 'none'"),
                                org.hamcrest.Matchers.containsString("frame-ancestors 'none'"))))
                .andExpect(header().string("Permissions-Policy",
                        org.hamcrest.Matchers.containsString("camera=()")));
    }

    @Test
    void sessionFilterIsRegisteredOnlyInsideSpringSecurityChain() {
        org.junit.jupiter.api.Assertions.assertFalse(sessionAuthenticationFilterRegistration.isEnabled());
        org.junit.jupiter.api.Assertions.assertFalse(otpAbuseProtectionFilterRegistration.isEnabled());
        var filters = securityFilterChain.getFilters();
        org.junit.jupiter.api.Assertions.assertEquals(1L, filters.stream().filter(AdminMfaFilter.class::isInstance).count());
        int sessionIndex = java.util.stream.IntStream.range(0, filters.size())
                .filter(i -> filters.get(i) instanceof SessionAuthenticationFilter).findFirst().orElseThrow();
        int mfaIndex = java.util.stream.IntStream.range(0, filters.size())
                .filter(i -> filters.get(i) instanceof AdminMfaFilter).findFirst().orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(mfaIndex > sessionIndex);
    }

    @Test
    void buyerSessionRoleOverridesSellerPrimaryRoleOnProtectedBuyerRoute() throws Exception {
        when(authService.requireUser("buyer-session"))
                .thenReturn(UserEntity.builder().userId("multi-role-user").role("SELLER").build());
        when(authService.requireSessionRole("buyer-session")).thenReturn("BUYER");

        mockMvc.perform(get("/buyers/me/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isOk())
                .andExpect(content().string("buyer-protected"));
    }

    @Test
    void databasePresetDoesNotBypassSessionBoundAdminMfa() throws Exception {
        when(authService.requireUser("admin-session"))
                .thenReturn(UserEntity.builder().userId("admin-1").role("ADMIN").build());
        when(authService.requireSessionRole("admin-session")).thenReturn("ADMIN");
        Cookie session = new Cookie(SessionAuthenticationFilter.SESSION_COOKIE, "admin-session");
        mockMvc.perform(get("/admin/diagnostics").param("preset", "TABLE_INVENTORY").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_MFA_REQUIRED"));
        when(adminMfaService.isStepUpValid("admin-1", "admin-session", "fresh-step-up")).thenReturn(true);
        mockMvc.perform(get("/admin/diagnostics").param("preset", "TABLE_INVENTORY")
                        .cookie(session, new Cookie(AdminMfaController.STEP_UP_COOKIE, "fresh-step-up")))
                .andExpect(status().isOk()).andExpect(content().string("admin-diagnostics"));
    }

    @Test
    void invalidBearerTokenDoesNotGrantAccessToProtectedRoute() throws Exception {
        when(authService.requireUser("expired-session")).thenThrow(new IllegalStateException("expired"));

        mockMvc.perform(get("/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer expired-session"))
                .andExpect(status().is4xxClientError());
    }

    @RestController
    static class ProbeController {
        @GetMapping("/buyers/products/search")
        String publicBuyerSearch() { return "public"; }

        @GetMapping("/daily-help/services")
        String publicDailyHelpServices() { return "public"; }

        @GetMapping("/daily-help/availability")
        String publicDailyHelpAvailability() { return "public"; }

        @GetMapping("/seller-service-area")
        String publicSellerServiceArea() { return "public"; }

        @PutMapping("/seller-service-area")
        String protectedSellerServiceAreaMutation() { return "admin-updated"; }

        @PostMapping("/auth/send-otp")
        String publicSendOtp() { return "public"; }

        @PostMapping("/seller-registration/leads")
        ResponseEntity<String> publicLead() { return ResponseEntity.status(HttpStatus.CREATED).body("public"); }

        @PostMapping("/analytics/search")
        ResponseEntity<Void> publicSearchAnalytics() { return ResponseEntity.accepted().build(); }

        @GetMapping("/v3/api-docs/test")
        String protectedApiDocs() { return "admin-docs"; }

        @GetMapping("/admin/diagnostics")
        String protectedDiagnostics() { return "admin-diagnostics"; }

        @GetMapping("/auth/me")
        String protectedAuthMe() { return "protected"; }

        @GetMapping("/buyers/me/orders")
        String protectedBuyerOrders() { return "buyer-protected"; }
    }
}
