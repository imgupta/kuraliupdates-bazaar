package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerSubscriptionBillingServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerSubscriptionBillingService billing;

    @Test
    void generatesMonthlyInvoicesAndSubscriptionLedgerEntriesForHybridAndSubscriptionPlans() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(
                Map.of("SELLER_ID","SELLER-1","PRICING_MODEL","HYBRID","MONTHLY_FEE",new BigDecimal("299.00")),
                Map.of("SELLER_ID","SELLER-2","PRICING_MODEL","SUBSCRIPTION","MONTHLY_FEE",new BigDecimal("499.00"))));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        int created=billing.generateInvoices(LocalDate.of(2026,11,17));

        assertEquals(2,created);
        verify(jdbc,times(2)).update(contains("INSERT INTO SELLER_SUBSCRIPTION_INVOICES"),any(Object[].class));
        verify(jdbc,times(2)).update(contains("INSERT INTO SELLER_COMMISSION_LEDGER"),any(Object[].class));
    }

    @Test
    void subscriptionInvoiceDirectoryCanListAllInvoicesForAdmin() {
        List<Map<String,Object>> expected = List.of(Map.of("INVOICE_ID", "SUB-1"));
        when(jdbc.queryForList(contains("FROM SELLER_SUBSCRIPTION_INVOICES ORDER BY"), any(Object[].class)))
                .thenReturn(expected);

        assertSame(expected, billing.invoices(null));
        verify(jdbc).queryForList(contains("FROM SELLER_SUBSCRIPTION_INVOICES ORDER BY"), any(Object[].class));
    }

    @Test
    void subscriptionInvoiceDirectoryCanFilterBySeller() {
        List<Map<String,Object>> expected = List.of(Map.of("INVOICE_ID", "SUB-1", "SELLER_ID", "SELLER-1"));
        when(jdbc.queryForList(contains("WHERE SELLER_ID=?"), any(Object[].class))).thenReturn(expected);

        assertSame(expected, billing.invoices("SELLER-1"));
        verify(jdbc).queryForList(contains("WHERE SELLER_ID=?"), any(Object[].class));
    }

    @Test
    void recordsExternalSubscriptionPaymentWithoutInitiatingAnyPaymentTransfer() {
        Map<String,Object> issued=Map.of("INVOICE_ID","SUB-1","AMOUNT",new BigDecimal("299.00"),"STATUS","ISSUED");
        Map<String,Object> paid=Map.of("INVOICE_ID","SUB-1","SELLER_ID","SELLER-1","AMOUNT",new BigDecimal("299.00"),"STATUS","PAID");
        when(jdbc.queryForMap(anyString(),any(Object[].class))).thenReturn(issued,paid);
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        Map<String,Object> result=billing.recordExternalPayment("SELLER-1","SUB-1","UPI","UTR-123456","admin@example.test");

        assertEquals("PAID",result.get("STATUS"));
        verify(jdbc).update(contains("ENTRY_TYPE"),any(Object[].class));
        verify(jdbc).update(contains("UPDATE SELLER_SUBSCRIPTION_INVOICES"),any(Object[].class));
    }

    @Test
    void rejectsUnverifiedOrMissingExternalPaymentReference() {
        assertThrows(IllegalArgumentException.class,
                ()->billing.recordExternalPayment("SELLER-1","SUB-1","UPI","bad","admin"));
        verifyNoInteractions(jdbc);
    }
}
