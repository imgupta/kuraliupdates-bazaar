package com.kuraliupdates.bazaar.service;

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
class SellerBillingSummaryServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerBillingInvoiceService invoiceService;
    @InjectMocks private SellerBillingSummaryService service;

    @Test
    void summaryProjectsAllSellerBillingBucketsWithoutMixingDeliveryFeesIntoSellerCharges() {
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(BigDecimal.ZERO);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(new java.util.ArrayList<>());
        when(invoiceService.sellerInvoices("seller-1")).thenReturn(List.of());

        Map<String, Object> result = service.sellerBilling("seller-1");

        assertEquals("seller-1", result.get("sellerId"));
        assertEquals("INR", result.get("currency"));
        assertEquals(new BigDecimal("0.00"), result.get("prepaidBalance"));
        assertEquals(new BigDecimal("0.00"), result.get("availableCredit"));
        assertEquals(new BigDecimal("0.00"), result.get("outstandingAmount"));
        assertEquals("NOT_CONFIGURED", result.get("platformFeeStatus"));
        assertTrue(((List<?>) result.get("orderCharges")).isEmpty());
        assertTrue(((List<?>) result.get("topups")).isEmpty());
        assertTrue(((List<?>) result.get("prepaidLedger")).isEmpty());
        assertEquals("Delivery fees shown on customer orders are not seller charges. Only verified seller commercial ledger entries are included.",
                result.get("notice"));
        verify(invoiceService).sellerInvoices("seller-1");
    }
}
