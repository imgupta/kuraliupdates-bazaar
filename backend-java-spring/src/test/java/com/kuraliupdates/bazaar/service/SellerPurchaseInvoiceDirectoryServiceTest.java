package com.kuraliupdates.bazaar.service;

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
class SellerPurchaseInvoiceDirectoryServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPurchaseInvoiceDirectoryService service;

    @Test
    void listReturnsOnlyLatestNeedsReviewInvoiceForSeller() {
        List<Map<String, Object>> rows = List.of(Map.of("INVOICE_ID", "invoice-1"));
        when(jdbc.queryForList(contains("INVOICE_STATUS='NEEDS_REVIEW'"), eq("seller-1"))).thenReturn(rows);

        assertEquals(rows, service.listNeedsReview("seller-1"));

        verify(jdbc).queryForList(contains("ORDER BY CREATED_AT DESC FETCH FIRST 1 ROW ONLY"), eq("seller-1"));
    }
}
