package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerCreditPolicyService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerCreditPolicyControllerTest {
    private final SellerCreditPolicyService policies = mock(SellerCreditPolicyService.class);
    private final AuthService authService = mock(AuthService.class);
    private final SellerRepository sellers = mock(SellerRepository.class);
    private final SellerCreditPolicyController controller = new SellerCreditPolicyController(policies, authService, sellers);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").email("admin@example.test")
                .name("Admin").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private void stubSeller(String token) {
        UserEntity user = UserEntity.builder().userId("user-1").email("seller@example.test")
                .name("Seller").role("SELLER").build();
        when(authService.requireUser(token)).thenReturn(user);
        when(authService.requireSessionRole(token)).thenReturn("SELLER");
        when(sellers.findByUserId("user-1")).thenReturn(Optional.of(
                SellerEntity.builder().sellerId("seller-1").userId("user-1").build()));
    }

    @Test
    void adminCanReadSellerAssessmentAndMissingSellerMapsToNotFound() {
        Map<String,Object> assessment = Map.of("billingMode", "PREPAID", "prepaidBalance", new BigDecimal("100.00"));
        when(policies.sellerAssessment("seller-1")).thenReturn(assessment);

        assertSame(assessment, controller.getSellerPolicy("seller-1", admin()));

        when(policies.sellerAssessment("missing")).thenThrow(new org.springframework.dao.EmptyResultDataAccessException(1));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class,
                () -> controller.getSellerPolicy("missing", admin())).getStatus());
    }

    @Test
    void policyAndEnforcementChangesUseStableAuthenticatedAdminUserId() {
        var admin = admin();
        var policy = new SellerCreditPolicyService.PolicyChange("POSTPAID", new BigDecimal("100.00"),
                new BigDecimal("5000.00"), 14, 3, true, false, null,
                "Approved credit terms", "EVIDENCE-1");
        Map<String,Object> policyResult = Map.of("sellerId", "seller-1", "billingMode", "POSTPAID");
        Map<String,Object> gateResult = Map.of("enforcementMode", "WARN_ONLY", "previousMode", "OFF",
                "automaticSellerPause", false);
        when(policies.updatePolicy("seller-1", policy, "admin-1")).thenReturn(policyResult);
        when(policies.updateEnforcementMode("WARN_ONLY", "Pilot rollout", "EVIDENCE-2", "admin-1"))
                .thenReturn(gateResult);

        assertSame(policyResult, controller.updateSellerPolicy("seller-1", policy, admin));
        assertSame(gateResult, controller.updateEnforcement(
                new SellerCreditPolicyController.EnforcementChange("WARN_ONLY", "Pilot rollout", "EVIDENCE-2"), admin));

        verify(policies).updatePolicy("seller-1", policy, "admin-1");
        verify(policies).updateEnforcementMode("WARN_ONLY", "Pilot rollout", "EVIDENCE-2", "admin-1");
    }

    @Test
    void adminPolicyAndEnforcementRoutesRejectBuyerOrMalformedPrincipalBeforeServiceWrite() {
        UserEntity buyer = UserEntity.builder().userId("buyer-1").email("buyer@example.test")
                .role("BUYER").build();
        var buyerAuth = new UsernamePasswordAuthenticationToken(buyer, "session",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        var malformed = new UsernamePasswordAuthenticationToken("admin-1", "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var policy = new SellerCreditPolicyService.PolicyChange("PREPAID", BigDecimal.ZERO,
                BigDecimal.ZERO, 7, 3, false, false, null, "Review", "EVIDENCE");

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.updateSellerPolicy("seller-1", policy, buyerAuth)).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class,
                () -> controller.updateSellerPolicy("seller-1", policy, malformed)).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class,
                () -> controller.updateEnforcement(new SellerCreditPolicyController.EnforcementChange(
                        "OFF", "Reason", "EVIDENCE"), malformed)).getStatus());
        verifyNoInteractions(policies);
    }

    @Test
    void sellerNoticesAndReadAcknowledgementAreScopedToAuthenticatedSellerProfile() {
        stubSeller("seller-session");
        List<Map<String,Object>> notices = List.of(Map.of("noticeId", "notice-1", "readAt", null));
        Map<String,Object> expected = Map.of("noticeId", "notice-1", "read", true);
        when(policies.sellerNotices("seller-1")).thenReturn(List.of(Map.of("noticeId", "notice-1")));
        doNothing().when(policies).markNoticeRead("seller-1", "notice-1");

        assertEquals("notice-1", controller.sellerNotices("Bearer seller-session").get(0).get("noticeId"));
        assertEquals(expected, controller.markNoticeRead("Bearer seller-session", "notice-1"));

        verify(policies).sellerNotices("seller-1");
        verify(policies).markNoticeRead("seller-1", "notice-1");
    }

    @Test
    void sellerCannotReadOrMarkAnotherSellersNoticeAndBuyerSessionIsRejected() {
        stubSeller("seller-session");
        doThrow(new IllegalArgumentException("Credit notice not found"))
                .when(policies).markNoticeRead("seller-1", "foreign-notice");

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class,
                () -> controller.markNoticeRead("Bearer seller-session", "foreign-notice")).getStatus());

        when(authService.requireUser("buyer-session")).thenReturn(UserEntity.builder()
                .userId("buyer-1").email("buyer@example.test").role("BUYER").build());
        when(authService.requireSessionRole("buyer-session")).thenReturn("BUYER");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.sellerNotices("Bearer buyer-session")).getStatus());
        verify(policies, never()).sellerNotices("buyer-1");
    }
}
