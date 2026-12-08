package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerDocumentEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerDocumentServiceTest {
    private static final String SELLER = "seller-1";
    private static final String ID = "sdoc-1";
    private static final byte[] PDF = "%PDF-1.7 synthetic".getBytes();

    @Mock private SellerDocumentRepository docs;
    @Mock private MalwareScanner scanner;
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerDocumentService service;

    @Test
    void cleanUploadPersistsDocumentAndReturnsCreatedStatus() {
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("true");
        when(scanner.scan(any(byte[].class))).thenReturn(MalwareScanner.ScanResult.CLEAN);
        when(docs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.upload(SELLER, "shop_front_photo", "shop front.pdf", "application/pdf", PDF);

        assertEquals(201, result.get("httpStatus"));
        assertEquals("CLEAN", result.get("scanStatus"));
        ArgumentCaptor<SellerDocumentEntity> saved = ArgumentCaptor.forClass(SellerDocumentEntity.class);
        verify(docs, atLeast(2)).save(saved.capture());
        SellerDocumentEntity finalDoc = saved.getAllValues().get(saved.getAllValues().size()-1);
        assertEquals(SELLER, finalDoc.getSellerId());
        assertEquals("SHOP_FRONT_PHOTO", finalDoc.getDocumentType());
        assertEquals("shop_front.pdf", finalDoc.getFileName());
        assertArrayEquals(PDF, finalDoc.getDocumentData());
    }

    @Test
    void scannerFailureLeavesDocumentQuarantined() {
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("true");
        when(scanner.scan(any(byte[].class))).thenThrow(new IllegalStateException("unavailable"));
        when(docs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.upload(SELLER, "GST_CERTIFICATE", "gst.pdf", "application/pdf", PDF);

        assertEquals(202, result.get("httpStatus"));
        assertEquals("SCAN_FAILED", result.get("scanStatus"));
        verify(docs, atLeast(2)).save(any(SellerDocumentEntity.class));
    }

    @Test
    void rejectsUnsupportedTypeMimeOversizeAndMismatchedSignatureBeforePersistence() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.upload(SELLER, "UNKNOWN", "x.pdf", "application/pdf", PDF)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.upload(SELLER, "GST_CERTIFICATE", "x.exe", "application/octet-stream", PDF)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.upload(SELLER, "GST_CERTIFICATE", "x.pdf", "application/pdf", new byte[5])).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.upload(SELLER, "GST_CERTIFICATE", "x.pdf", "application/pdf", new byte[5 * 1024 * 1024 + 1])).getStatus());
        verifyNoInteractions(docs, scanner);
    }

    @Test
    void disabledScannerMarksDocumentNotScannedWithoutCallingScanner() {
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("false");
        when(docs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.upload(SELLER, "GST_CERTIFICATE", "gst.pdf", "application/pdf", PDF);

        assertEquals(201, result.get("httpStatus"));
        assertEquals("NOT_SCANNED", result.get("scanStatus"));
        verifyNoInteractions(scanner);
    }

    @Test
    void metadataIsSellerScopedAndNeverContainsDocumentBytes() {
        SellerDocumentEntity document = cleanDocument();
        when(docs.findBySellerIdOrderByUploadedAtDesc(SELLER)).thenReturn(List.of(document));

        var result = service.metadata(SELLER);

        assertEquals(1, result.size());
        assertEquals(ID, result.get(0).get("documentId"));
        assertFalse(result.get(0).containsKey("documentData"));
        verify(docs).findBySellerIdOrderByUploadedAtDesc(SELLER);
    }

    @Test
    void documentLookupIsScopedToSellerAndReturnsNotFoundForOtherSeller() {
        when(docs.findByDocumentIdAndSellerId(ID, "other")).thenReturn(Optional.empty());
        ApiException error = assertThrows(ApiException.class, () -> service.findDocument("other", ID));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }

    @Test
    void verificationRequiresCleanScanAndValidRejectionReason() {
        SellerDocumentEntity quarantined = cleanDocument();
        quarantined.setScanStatus("SCAN_FAILED");
        when(docs.findByDocumentIdAndSellerId(ID, SELLER)).thenReturn(Optional.of(quarantined));
        assertEquals(HttpStatus.LOCKED, assertThrows(ApiException.class,
                () -> service.verify(SELLER, ID, "VERIFIED", null, "admin")).getStatus());

        SellerDocumentEntity clean = cleanDocument();
        when(docs.findByDocumentIdAndSellerId(ID, SELLER)).thenReturn(Optional.of(clean));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.verify(SELLER, ID, "REJECTED", " ", "admin")).getStatus());
        verify(docs, never()).save(any());
    }

    @Test
    void adminRejectionPersistsReasonAndActor() {
        SellerDocumentEntity clean = cleanDocument();
        when(docs.findByDocumentIdAndSellerId(ID, SELLER)).thenReturn(Optional.of(clean));
        when(docs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.verify(SELLER, ID, "rejected", "Improve image", "admin-1");

        assertEquals("REJECTED", result.get("verificationStatus"));
        assertEquals("Improve image", clean.getRejectionReason());
        assertEquals("admin-1", clean.getVerifiedBy());
        assertNotNull(clean.getVerifiedAt());
        verify(docs).save(clean);
    }

    @Test
    void notScannedDocumentsAreAccessibleOnlyWhenScanningIsDisabled() {
        SellerDocumentEntity document = cleanDocument();
        document.setScanStatus("NOT_SCANNED");
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("false");
        assertDoesNotThrow(() -> service.requireClean(document));

        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("true");
        assertEquals(HttpStatus.LOCKED, assertThrows(ApiException.class,
                () -> service.requireClean(document)).getStatus());
    }

    private SellerDocumentEntity cleanDocument() {
        return SellerDocumentEntity.builder().documentId(ID).sellerId(SELLER)
                .documentType("SHOP_FRONT_PHOTO").fileName("shop.pdf").contentType("application/pdf")
                .fileSize((long) PDF.length).documentData(PDF).verificationStatus("PENDING")
                .scanStatus("CLEAN").scanResult("ClamAV reported clean")
                .uploadedAt(java.time.LocalDateTime.now()).build();
    }
}
