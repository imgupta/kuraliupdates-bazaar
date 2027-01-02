package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerBillingInvoiceService;
import com.kuraliupdates.bazaar.service.SellerFinancialReconciliationReadService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerFinancialReconciliationControllerTest {
    private final SellerBillingInvoiceService invoices = mock(SellerBillingInvoiceService.class);
    private final SellerFinancialReconciliationReadService reads = mock(SellerFinancialReconciliationReadService.class);
    private final AdminSellerFinancialReconciliationController controller =
            new AdminSellerFinancialReconciliationController(invoices, reads);

    private UsernamePasswordAuthenticationToken admin() {
        return new UsernamePasswordAuthenticationToken("admin@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void sellerSearchRequiresAdminAndNormalizesQueryBeforeReadService() {
        var actor = admin();
        List<Map<String,Object>> expected = List.of(Map.of("SELLER_ID", "seller-1"));
        when(reads.sellers("KURALI")).thenReturn(expected);

        assertSame(expected, controller.sellers(" kurali ", actor));
        verify(reads).sellers("KURALI");
    }

    @Test
    void sellerSearchRejectsOversizedQueryBeforeDatabaseRead() {
        assertThrows(ApiException.class, () -> controller.sellers("x".repeat(101), admin()));
        verifyNoInteractions(reads);
    }

    @Test
    void ordersValidateDateRangeAndPaginationBeforeDelegatingSellerScopedQuery() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        Map<String,Object> expected = Map.of("rows", List.of(), "total", 0);
        when(reads.orders("seller-1", from, to, "DELIVERED", "PAID", "NOT_INVOICED", 1, 25))
                .thenReturn(expected);

        assertSame(expected, controller.orders("seller-1", from, to, "DELIVERED", "PAID",
                "NOT_INVOICED", 1, 25, admin()));
        verify(reads).orders("seller-1", from, to, "DELIVERED", "PAID", "NOT_INVOICED", 1, 25);

        assertThrows(ApiException.class, () -> controller.orders("seller-1", from, from.plusMonths(7),
                null, null, null, 0, 50, admin()));
        assertThrows(ApiException.class, () -> controller.orders("seller-1", from, to,
                null, null, null, 0, 101, admin()));
    }

    @Test
    void summaryIssuesAndOrderDetailDelegateToSellerScopedReadService() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        when(reads.summary("seller-1", from, to, null, null, null)).thenReturn(Map.of("total", 1));
        when(reads.issues("seller-1", from, to, null, null, null)).thenReturn(List.of(Map.of("issue", "MISSING_FINANCIAL_SNAPSHOT")));
        when(reads.orderDetail("seller-1", "order-1")).thenReturn(Map.of("orderId", "order-1"));

        assertEquals(1, controller.summary("seller-1", from, to, null, null, null, admin()).get("total"));
        assertEquals(1, controller.issues("seller-1", from, to, null, null, null, admin()).size());
        assertEquals("order-1", controller.orderDetail("seller-1", "order-1", admin()).get("orderId"));
    }

    @Test
    void invoicePreviewAndGenerationDelegateSelectedSellerAndPeriod() {
        LocalDate period = LocalDate.of(2026, 11, 1);
        when(invoices.previewSellerMonthly("seller-1", period)).thenReturn(Map.of("canIssue", true));
        when(invoices.issueReviewed("seller-1", period, "a".repeat(64))).thenReturn(Map.of("invoiceId", "INV-1"));

        assertEquals(true, controller.preview("seller-1", period, admin()).get("canIssue"));
        assertEquals("INV-1", controller.generate("seller-1", "a".repeat(64), period, admin()).get("invoiceId"));
    }

    @Test
    void invoicePdfIsSellerScopedAndNeverCached() {
        when(reads.invoiceSellerId("INV-1")).thenReturn("seller-1");
        when(invoices.renderInvoicePdf("INV-1", "seller-1")).thenReturn(new byte[]{1, 2, 3});

        var response = controller.invoicePdf("INV-1", admin());

        assertArrayEquals(new byte[]{1, 2, 3}, response.getBody());
        assertEquals("no-store", response.getHeaders().getFirst("Cache-Control"));
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("INV-1.pdf"));
        verify(invoices).renderInvoicePdf("INV-1", "seller-1");
    }

    @Test
    void invoiceEmailStatusIsExplicitlyReadFromReconciliationService() {
        when(reads.emailStatus("INV-1")).thenReturn(Map.of("STATUS", "NOT_CONFIGURED"));

        assertEquals("NOT_CONFIGURED", controller.emailStatus("INV-1", admin()).get("STATUS"));
        verify(reads).emailStatus("INV-1");
    }

    @Test
    void nonAdministratorCannotReadReconciliation() {
        var seller = new UsernamePasswordAuthenticationToken("seller@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(ApiException.class, () -> controller.sellers(null, seller));
        verifyNoInteractions(reads, invoices);
    }
}
