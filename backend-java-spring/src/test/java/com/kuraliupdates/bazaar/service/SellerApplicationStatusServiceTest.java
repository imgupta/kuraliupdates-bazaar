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
class SellerApplicationStatusServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerApplicationReadService readService;
    @InjectMocks private SellerApplicationStatusService service;

    private static Map<String, Object> application(String status, String gst, String fssai) {
        return Map.of("applicationId", "app-1", "status", status,
                "details", Map.of("gstNumber", gst, "fssaiNumber", fssai));
    }

    @Test
    void submittedApplicationCanMoveToReviewAndAuditIsRecorded() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("SUBMITTED"));
        Map<String, Object> app = application("SUBMITTED", "", "");
        Map<String, Object> updated = application("UNDER_REVIEW", "", "");
        when(readService.read("app-1", false, null)).thenReturn(app, updated);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.changeStatus("app-1", "under_review", null, "admin");

        assertEquals("UNDER_REVIEW", result.get("status"));
        verify(jdbc).update(contains("SET STATUS=?"), eq("UNDER_REVIEW"), isNull(), any(), eq("app-1"), eq("SUBMITTED"));
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
    }

    @Test
    void approvalRequiresCleanAndVerifiedShopFrontAndConditionalTaxDocuments() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("UNDER_REVIEW"));
        Map<String, Object> app = application("UNDER_REVIEW", "GST-1", "FSSAI-1");
        when(readService.read("app-1", false, null)).thenReturn(app, app);
        when(jdbc.queryForList(anyString(), eq("app-1"))).thenReturn(List.of(
                Map.of("DOCUMENT_TYPE", "SHOP_FRONT_PHOTO", "SCAN_STATUS", "CLEAN", "VERIFICATION_STATUS", "VERIFIED"),
                Map.of("DOCUMENT_TYPE", "GST_CERTIFICATE", "SCAN_STATUS", "CLEAN", "VERIFICATION_STATUS", "VERIFIED"),
                Map.of("DOCUMENT_TYPE", "FSSAI_CERTIFICATE", "SCAN_STATUS", "CLEAN", "VERIFICATION_STATUS", "VERIFIED")));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        service.changeStatus("app-1", "APPROVED", "Verified documents", "admin");

        verify(jdbc).update(contains("UPDATE SELLER_ONBOARDING_LEADS"), any(Object[].class));
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
    }

    @Test
    void invalidTransitionAndMissingRejectionReasonAreRejectedBeforeWrites() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("APPROVED"));
        assertThrows(ApiException.class, () -> service.changeStatus("app-1", "REJECTED", " ", "admin"));
        when(readService.read("app-1", false, null)).thenReturn(application("APPROVED", "", ""));

        assertThrows(ApiException.class, () -> service.changeStatus("app-1", "UNDER_REVIEW", null, "admin"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void approvalRejectsMissingOrUnverifiedRequiredDocuments() {
        when(jdbc.queryForList(contains("STATUS FROM SELLER_APPLICATIONS"), eq(String.class), eq("app-1"))).thenReturn(List.of("UNDER_REVIEW"));
        when(readService.read("app-1", false, null)).thenReturn(application("UNDER_REVIEW", "", ""));
        when(jdbc.queryForList(anyString(), eq("app-1"))).thenReturn(List.of());

        assertThrows(ApiException.class, () -> service.changeStatus("app-1", "APPROVED", null, "admin"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
