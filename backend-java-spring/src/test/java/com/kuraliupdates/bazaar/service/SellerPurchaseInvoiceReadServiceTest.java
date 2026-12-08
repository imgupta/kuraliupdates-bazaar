package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPurchaseInvoiceReadServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerInvoiceLineParser parser;
    @InjectMocks private SellerPurchaseInvoiceReadService service;

    @Test
    void invoiceDetailScopesHeaderAndOcrToSellerAndReturnsOrderedItems() {
        Map<String, Object> header = new java.util.LinkedHashMap<>(Map.of("INVOICE_ID", "invoice-1"));
        List<Map<String, Object>> items = List.of(Map.of("ITEM_ID", "item-1"));
        when(jdbc.queryForMap(contains("WHERE INVOICE_ID=? AND SELLER_ID=?"), any(Object[].class))).thenReturn(header);
        when(jdbc.queryForList(contains("ORDER BY LINE_NUMBER"), eq("invoice-1"))).thenReturn(items);
        when(jdbc.queryForObject(contains("SELECT OCR_TEXT"), eq(String.class), eq("invoice-1"), eq("seller-1")))
                .thenReturn("OCR text");
        when(parser.parse("OCR text")).thenReturn(new SellerInvoiceLineParser.ParseResult("PURCHASE_INVOICE", List.of()));

        Map<String, Object> result = service.invoice("invoice-1", "seller-1");

        assertEquals(items, result.get("items"));
        assertEquals("PURCHASE_INVOICE", result.get("documentType"));
        verify(jdbc).queryForMap(contains("SELLER_ID=?"), eq("invoice-1"), eq("seller-1"));
        verify(jdbc).queryForObject(contains("SELLER_ID=?"), eq(String.class), eq("invoice-1"), eq("seller-1"));
    }

    @Test
    void pointOfSaleReceiptIsFlaggedForSellerReview() {
        Map<String, Object> header = new java.util.LinkedHashMap<>(Map.of("INVOICE_ID", "invoice-2"));
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(header);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class)))
                .thenReturn("table 4 waiter 2 thank you visit again");
        when(parser.parse(anyString())).thenReturn(new SellerInvoiceLineParser.ParseResult("SALES_RECEIPT", List.of()));

        Map<String, Object> result = service.invoice("invoice-2", "seller-1");

        assertEquals("SALES_RECEIPT", result.get("documentType"));
        assertTrue(String.valueOf(result.get("reviewMessage")).contains("point-of-sale receipt"));
    }
}
