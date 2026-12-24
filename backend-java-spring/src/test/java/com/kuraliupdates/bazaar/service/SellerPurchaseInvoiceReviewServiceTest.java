package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPurchaseInvoiceReviewServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPurchaseInvoiceReviewService service;

    @Test
    void manualItemRequiresOwnedDraftAndAddsPendingLine() {
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(contains("MAX(LINE_NUMBER)"), eq(Integer.class), any(Object[].class))).thenReturn(3);

        Map<String, Object> result = service.addManualItem("invoice-1", "seller-1", "  Milk  ",
                new BigDecimal("2"), null, new BigDecimal("12.50"));

        assertEquals("PENDING_REVIEW", result.get("status"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS"), any(), eq("invoice-1"),
                eq(3), eq("Milk"), eq(new BigDecimal("2")), eq("piece"), eq(new BigDecimal("12.50")),
                eq(new BigDecimal("100")), eq("PENDING"), any(), any());
    }

    @Test
    void itemReviewCalculatesDiscountAndEstimatedMargin() {
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                "ITEM_ID", "item-1", "PURCHASE_UNIT_COST", new BigDecimal("60.00"),
                "MRP", new BigDecimal("100.00")));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.reviewItem("invoice-1", "seller-1", "item-1",
                new BigDecimal("2"), new BigDecimal("100.00"), new BigDecimal("80.00"));

        assertEquals(new BigDecimal("20.00"), result.get("discountPercent"));
        assertEquals(new BigDecimal("20.00"), result.get("estimatedGrossMargin"));
        verify(jdbc).update(contains("REVIEW_STATUS='CONFIRMED'"), any(Object[].class));
    }

    @Test
    void skipItemIsSellerScopedAndRequiresPendingLine() {
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.update(contains("REVIEW_STATUS='SKIPPED'"), any(Object[].class))).thenReturn(1);

        assertEquals("SKIPPED", service.skipItem("invoice-1", "seller-1", "item-1").get("status"));

        verify(jdbc).update(contains("h.SELLER_ID=?"), any(Object[].class));
    }

    @Test
    void completeReviewRequiresOwnedDraftAndNoPendingLines() {
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0, 2);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.completeReview("invoice-1", "seller-1");

        assertEquals("CONFIRMED", result.get("status"));
        assertEquals(2, result.get("confirmedItems"));
        verify(jdbc).update(contains("INVOICE_STATUS='CONFIRMED'"), any(Object[].class));
    }

    @Test
    void reviewCompletionRejectsPendingOrEmptyConfirmedLines() {
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(1, 0);
        assertThrows(ApiException.class, () -> service.completeReview("invoice-1", "seller-1"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
