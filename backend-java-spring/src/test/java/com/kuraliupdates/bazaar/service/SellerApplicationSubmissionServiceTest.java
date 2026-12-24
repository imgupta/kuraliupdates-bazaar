package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationSubmissionServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerApplicationReadService readService;
    @Mock private SellerOnboardingLeadService sellerLeads;
    @InjectMocks private SellerApplicationSubmissionService service;

    private static Map<String, Object> application(boolean agreement, String leadId) {
        Map<String, Object> details = Map.of("ownerName", "Owner", "email", "owner@example.test",
                "phone", "9876543210", "shopName", "Kurali Store", "agreementAccepted", agreement,
                "leadId", leadId, "gstNumber", "", "fssaiNumber", "");
        return Map.of("status", "IN_PROGRESS", "details", details);
    }

    @Test
    void adminSubmissionRequiresAgreementAndCleanShopFrontAndAuditsTransition() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("IN_PROGRESS"));
        when(readService.read("app-1", false, null)).thenReturn(application(true, "lead-1"));
        when(jdbc.queryForList(contains("SELLER_APPLICATION_DOCUMENTS"), eq("app-1"))).thenReturn(List.of(
                Map.of("DOCUMENT_TYPE", "SHOP_FRONT_PHOTO", "SCAN_STATUS", "CLEAN")));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.submit("app-1", "admin@example.test", false, null);

        assertEquals("SUBMITTED", result.get("status"));
        verify(jdbc).update(contains("STATUS='SUBMITTED'"), any(Object[].class));
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
        verify(sellerLeads).markApplicationSubmitted("lead-1", "owner@example.test", "9876543210", "app-1");
    }

    @Test
    void sellerSubmissionRequiresVerifiedLeadAndSellerAgreement() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("IN_PROGRESS"));
        when(readService.read("app-1", true, "token")).thenReturn(application(true, "lead-1"));
        when(jdbc.queryForList(anyString(), eq("app-1"))).thenReturn(List.of(
                Map.of("DOCUMENT_TYPE", "SHOP_FRONT_PHOTO", "SCAN_STATUS", "CLEAN")));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        assertEquals("SUBMITTED", service.submit("app-1", "seller", true, "token").get("status"));
        verify(readService, times(2)).read("app-1", true, "token");
        verify(sellerLeads).markApplicationSubmitted("lead-1", "owner@example.test", "9876543210", "app-1");
    }

    @Test
    void missingCleanDocumentAndMissingSellerLeadPreventSubmission() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("IN_PROGRESS"));
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-2"))).thenReturn(List.of("IN_PROGRESS"));
        when(readService.read("app-1", false, null)).thenReturn(application(true, "lead-1"));
        when(jdbc.queryForList(anyString(), eq("app-1"))).thenReturn(List.of());

        assertThrows(ApiException.class, () -> service.submit("app-1", "admin", false, null));
        verify(jdbc, never()).update(anyString(), any(Object[].class));

        when(readService.read("app-2", true, "token")).thenReturn(application(true, ""));
        assertThrows(ApiException.class, () -> service.submit("app-2", "seller", true, "token"));
        verifyNoInteractions(sellerLeads);
    }

    @Test
    void adminSubmissionCannotBypassSellerAgreementAcceptance() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("IN_PROGRESS"));
        when(readService.read("app-1", false, null)).thenReturn(application(false, "lead-1"));

        assertThrows(ApiException.class, () -> service.submit("app-1", "admin", false, null));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verifyNoInteractions(sellerLeads);
    }
}
