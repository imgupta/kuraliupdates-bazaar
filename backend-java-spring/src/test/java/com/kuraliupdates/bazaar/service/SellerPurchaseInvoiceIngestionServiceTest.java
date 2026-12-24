package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPurchaseInvoiceIngestionServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerInvoiceOcrService ocr;
    @Mock private SellerInvoiceLineParser parser;
    @Mock private MalwareScanner malwareScanner;
    @Mock private SellerPurchaseInvoiceReadService invoiceReadService;
    @InjectMocks private SellerPurchaseInvoiceIngestionService service;

    private static SellerEntity seller() {
        return SellerEntity.builder().sellerId("seller-1").status("APPROVED").build();
    }

    private static byte[] pdf() {
        return "%PDF-1.7 purchase bill".getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void validPurchaseBillIsScannedHashedStoredAndParsedIntoDraftLines() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        byte[] bytes = pdf();
        when(jdbc.queryForObject(contains("KU_COMPLIANCE_CONFIG"), eq(String.class), eq("SELLER_BILL_MALWARE_SCAN_ENABLED")))
                .thenReturn("true");
        when(malwareScanner.scan(bytes)).thenReturn(MalwareScanner.ScanResult.CLEAN);
        when(ocr.extractPdfText(bytes)).thenReturn("Invoice OCR");
        when(parser.parse("Invoice OCR")).thenReturn(new SellerInvoiceLineParser.ParseResult("PURCHASE_INVOICE",
                List.of(new SellerInvoiceLineParser.Candidate("Milk", java.math.BigDecimal.ONE,
                        "piece", new java.math.BigDecimal("20.00"), new java.math.BigDecimal("90")))));
        when(jdbc.queryForList(contains("INVOICE_ID FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("seller-1"))).thenReturn(List.of());
        Map<String, Object> response = new java.util.LinkedHashMap<>();
        when(invoiceReadService.invoice(anyString(), eq("seller-1"))).thenReturn(response);

        Map<String, Object> result = service.upload(seller(), "../bill.pdf", "application/pdf", bytes.length, bytes);

        assertEquals("PURCHASE_INVOICE", result.get("documentType"));
        assertTrue(String.valueOf(result.get("message")).contains("Review every suggested product"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PURCHASE_INVOICES"),
                anyString(), eq("seller-1"), eq(".._bill.pdf"), eq("application/pdf"), eq(bytes.length),
                argThat(hash -> hash instanceof String value && value.matches("[0-9a-f]{64}")),
                eq(bytes), eq("EXTRACTED"), eq("Invoice OCR"), eq("NEEDS_REVIEW"), any(), any(),
                eq("CLEAN"), any());
        verify(jdbc).update(contains("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS"), any(), anyString(),
                eq(1), eq("Milk"), eq(java.math.BigDecimal.ONE), eq("piece"),
                eq(new java.math.BigDecimal("20.00")), eq(new java.math.BigDecimal("90")),
                eq("PENDING"), any(), any());
    }

    @Test
    void previousReviewDraftsAreLockedAndReplacedBeforeNewInvoiceInsert() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        byte[] bytes = pdf();
        when(jdbc.queryForObject(contains("KU_COMPLIANCE_CONFIG"), eq(String.class), any(Object[].class)))
                .thenReturn("false");
        when(ocr.extractPdfText(bytes)).thenReturn("");
        when(parser.parse("")).thenReturn(new SellerInvoiceLineParser.ParseResult("UNKNOWN", List.of()));
        when(jdbc.queryForList(contains("INVOICE_ID FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("seller-1"))).thenReturn(List.of("old-invoice"));
        when(invoiceReadService.invoice(anyString(), eq("seller-1"))).thenReturn(new java.util.LinkedHashMap<>());

        service.upload(seller(), "bill.pdf", "application/pdf", bytes.length, bytes);

        verify(jdbc).update("DELETE FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?", "old-invoice");
        verify(jdbc).update(contains("DELETE FROM SELLER_PURCHASE_INVOICES"), eq("old-invoice"), eq("seller-1"));
    }

    @Test
    void invalidFileSignatureAndUnapprovedSellerAreRejectedBeforeDatabaseWrites() {
        byte[] bytes = "not a pdf".getBytes(StandardCharsets.US_ASCII);
        assertThrows(ApiException.class, () -> service.upload(seller(), "bill.pdf",
                "application/pdf", bytes.length, bytes));
        SellerEntity pending = SellerEntity.builder().sellerId("seller-2").status("PENDING").build();
        assertThrows(ApiException.class, () -> service.upload(pending, "bill.pdf",
                "application/pdf", pdf().length, pdf()));
        verifyNoInteractions(jdbc, ocr, parser, malwareScanner, invoiceReadService);
    }

    @Test
    void infectedBillIsRejectedWithoutPersistingDocument() {
        byte[] bytes = pdf();
        when(jdbc.queryForObject(contains("KU_COMPLIANCE_CONFIG"), eq(String.class), any(Object[].class)))
                .thenReturn("true");
        when(malwareScanner.scan(bytes)).thenReturn(MalwareScanner.ScanResult.INFECTED);

        assertThrows(ApiException.class, () -> service.upload(seller(), "bill.pdf",
                "application/pdf", bytes.length, bytes));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verifyNoInteractions(ocr, parser, invoiceReadService);
    }
}
