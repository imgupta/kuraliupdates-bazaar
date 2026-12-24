package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerPaymentControllerTest {
    private final SellerDirectPaymentService payments = mock(SellerDirectPaymentService.class);
    private final AdminSellerPaymentController controller = new AdminSellerPaymentController(payments);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").email("admin@example.test").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session-token",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private UsernamePasswordAuthenticationToken seller() {
        return new UsernamePasswordAuthenticationToken("seller", "session-token",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    @Test
    void adminReadsDestinationsIssuesPolicyHistoryAndCodSettings() {
        var actor = admin();
        when(payments.adminDestinations("ALL")).thenReturn(List.of(Map.of("sellerId", "seller-1")));
        when(payments.adminOrderIssues("OPEN")).thenReturn(List.of(Map.of("issueId", "issue-1")));
        when(payments.complaintSuspensionPolicy()).thenReturn(Map.of("threshold", 5));
        when(payments.complaintSuspensionPolicyHistory()).thenReturn(List.of(Map.of("newThreshold", 5)));
        when(payments.codSettings()).thenReturn(List.of(Map.of("sellerId", "seller-1")));

        assertEquals(1, controller.list("ALL", actor).getBody().size());
        assertEquals(1, controller.orderIssues("OPEN", actor).getBody().size());
        assertEquals(5, controller.complaintSuspensionPolicy(actor).getBody().get("threshold"));
        assertEquals(1, controller.complaintSuspensionPolicyHistory(actor).getBody().size());
        assertEquals(1, controller.codSettings(actor).getBody().size());
    }

    @Test
    void issueStatusUpdateUsesAuthenticatedAdminEmail() {
        var actor = admin();
        when(payments.updateIssueStatus("issue-1", "RESOLVED", "admin@example.test"))
                .thenReturn(Map.of("issueId", "issue-1", "status", "RESOLVED"));

        var response = controller.updateIssue("issue-1", Map.of("status", "RESOLVED"), actor);

        assertEquals("RESOLVED", response.getBody().get("status"));
        verify(payments).updateIssueStatus("issue-1", "RESOLVED", "admin@example.test");
    }

    @Test
    void complaintThresholdRequiresAnExactIntegerAndAuthenticatedAdmin() {
        var actor = admin();
        when(payments.updateComplaintSuspensionPolicy(7, "admin@example.test"))
                .thenReturn(Map.of("threshold", 7));

        assertEquals(7, controller.updateComplaintSuspensionPolicy(Map.of("threshold", 7), actor)
                .getBody().get("threshold"));
        assertThrows(ApiException.class,
                () -> controller.updateComplaintSuspensionPolicy(Map.of("threshold", new java.math.BigDecimal("7.5")), actor));
        assertThrows(ApiException.class,
                () -> controller.updateComplaintSuspensionPolicy(Map.of("threshold", "7"), actor));
        verify(payments, times(1)).updateComplaintSuspensionPolicy(7, "admin@example.test");
    }

    @Test
    void codAndUpiActivationRequireExplicitBooleanValues() {
        var actor = admin();
        when(payments.updateCodEnabled("seller-1", true, "admin@example.test"))
                .thenReturn(Map.of("sellerId", "seller-1", "codEnabled", true));
        when(payments.setDestinationActive("seller-1", true, "admin@example.test"))
                .thenReturn(Map.of("sellerId", "seller-1", "active", true));

        assertEquals(true, controller.updateCod("seller-1", Map.of("enabled", true), actor).getBody().get("codEnabled"));
        assertEquals(true, controller.setActivation("seller-1", Map.of("active", true), actor).getBody().get("active"));
        assertThrows(ApiException.class, () -> controller.updateCod("seller-1", Map.of(), actor));
        assertThrows(ApiException.class, () -> controller.setActivation("seller-1", Map.of("active", "true"), actor));
        verify(payments, times(1)).updateCodEnabled("seller-1", true, "admin@example.test");
        verify(payments, times(1)).setDestinationActive("seller-1", true, "admin@example.test");
    }

    @Test
    void destinationReviewRequiresExplicitDecisionActivationAndReason() {
        var actor = admin();
        when(payments.reviewDestination("seller-1", true, true, "Verified ownership", "admin@example.test"))
                .thenReturn(Map.of("sellerId", "seller-1", "verificationStatus", "VERIFIED", "active", 1));

        assertEquals("VERIFIED", controller.review("seller-1",
                Map.of("approve", true, "activate", true, "reason", "Verified ownership"), actor)
                .getBody().get("verificationStatus"));
        assertThrows(ApiException.class, () -> controller.review("seller-1",
                Map.of("approve", false, "activate", true, "reason", "Rejected"), actor));
        assertThrows(ApiException.class, () -> controller.review("seller-1",
                Map.of("approve", false, "activate", false), actor));
        verify(payments, times(1)).reviewDestination("seller-1", true, true,
                "Verified ownership", "admin@example.test");
    }

    @Test
    void nonAdministratorCannotReadOrMutatePaymentDestinations() {
        var actor = seller();
        assertThrows(ApiException.class, () -> controller.list("ALL", actor));
        assertThrows(ApiException.class, () -> controller.updateCod("seller-1", Map.of("enabled", true), actor));
        assertThrows(ApiException.class, () -> controller.review("seller-1",
                Map.of("approve", true, "activate", true, "reason", "Verified"), actor));
        verifyNoInteractions(payments);
    }
}
