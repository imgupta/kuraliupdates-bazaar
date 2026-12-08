package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationReviewServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private MalwareScanner scanner;
    @InjectMocks private SellerApplicationReviewService service;

    @Test
    void uploadsValidApplicationDocumentIntoQuarantineThenRecordsCleanScan() {
        byte[] pdf = "%PDF-1.7 test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(jdbc.queryForObject(contains("KU_COMPLIANCE_CONFIG"), eq(String.class), eq("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED")))
                .thenReturn("true");
        when(scanner.scan(pdf)).thenReturn(MalwareScanner.ScanResult.CLEAN);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.upload("APP-1", "shop_front_photo", "../front photo.pdf",
                "application/pdf", pdf.length, pdf, "SELLER");

        assertEquals("SHOP_FRONT_PHOTO", result.get("documentType"));
        assertEquals("CLEAN", result.get("scanStatus"));
        verify(jdbc).update(contains("INSERT INTO SELLER_APPLICATION_DOCUMENTS"), anyString(), eq("APP-1"),
                eq("SHOP_FRONT_PHOTO"), eq(".._front_photo.pdf"), eq("application/pdf"),
                eq((long) pdf.length), eq(pdf), eq("SELLER"), any());
        verify(jdbc).update(contains("SET SCAN_STATUS=?"), eq("CLEAN"), any(), anyString());
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
    }

    @Test
    void malwareScannerFailureLeavesDocumentInScanFailedState() {
        byte[] pdf = "%PDF-1.7 test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(jdbc.queryForObject(contains("KU_COMPLIANCE_CONFIG"), eq(String.class), any(Object[].class)))
                .thenReturn("true");
        when(scanner.scan(pdf)).thenThrow(new IllegalStateException("scanner unavailable"));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.upload("APP-1", "GST_CERTIFICATE", "gst.pdf",
                "application/pdf", pdf.length, pdf, "admin");

        assertEquals("SCAN_FAILED", result.get("scanStatus"));
        verify(jdbc).update(contains("SET SCAN_STATUS=?"), eq("SCAN_FAILED"), isNull(), anyString());
    }

    @Test
    void invalidDocumentTypeAndSignatureAreRejectedBeforePersistence() {
        byte[] bytes = "not pdf".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertThrows(ApiException.class, () -> service.upload("APP-1", "UNKNOWN", "file.pdf",
                "application/pdf", bytes.length, bytes, "admin"));
        assertThrows(ApiException.class, () -> service.upload("APP-1", "GST_CERTIFICATE", "file.pdf",
                "application/pdf", bytes.length, bytes, "admin"));
        verifyNoInteractions(jdbc, scanner);
    }

    @Test
    void documentDirectoryRequiresApplicationAndReturnsMetadataProjection() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(Map.of("documentId", "DOC-1", "scanStatus", "CLEAN")));

        assertEquals("DOC-1", service.documents("APP-1").get(0).get("documentId"));
    }

    @Test
    void rejectsAssignmentToInactiveAdministrator() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1, 0);
        ApiException error = assertThrows(ApiException.class, () -> service.assign("APP-1", "inactive", "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(jdbc, never()).update(startsWith("UPDATE SELLER_APPLICATIONS"), any(), any(), any());
    }

    @Test
    void rejectsVerificationOfQuarantinedDocument() {
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class)))
                .thenReturn(List.of("PENDING"));
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-1", "VERIFIED", null, "admin"));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(startsWith("UPDATE SELLER_APPLICATION_DOCUMENTS"), any(), any(), any(), any());
    }

    @Test
    void requiresReasonWhenRejectingDocument() {
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-1", "REJECTED", "  ", "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(jdbc);
    }

    @Test
    void returnsNotFoundForDocumentOutsideRequestedApplication() {
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-OTHER", "REJECTED", "Fix this", "admin"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }
}
