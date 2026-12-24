package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerCommercialTermsService;
import com.kuraliupdates.bazaar.service.SellerSubscriptionBillingService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerCommercialControllerTest {
    private final SellerCommercialTermsService terms = mock(SellerCommercialTermsService.class);
    private final SellerSubscriptionBillingService billing = mock(SellerSubscriptionBillingService.class);
    private final AdminSellerCommercialController controller = new AdminSellerCommercialController(terms, billing);

    private UsernamePasswordAuthenticationToken admin() {
        return new UsernamePasswordAuthenticationToken("admin@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void commercialTermsUpdateDelegatesAuthenticatedActorAndUnchangedRequest() {
        var actor = admin();
        var request = new AdminSellerCommercialController.CommercialTermsRequest(
                "HYBRID", new BigDecimal("2.5"), new BigDecimal("499.00"), LocalDate.of(2027, 1, 1));
        Map<String,Object> expected = Map.of("sellerId", "seller-1", "pricingModel", "HYBRID");
        when(terms.updateTerms("seller-1", "HYBRID", new BigDecimal("2.5"),
                new BigDecimal("499.00"), LocalDate.of(2027, 1, 1), "admin@example.test"))
                .thenReturn(expected);

        assertSame(expected, controller.updateTerms("seller-1", request, actor));
        verify(terms).updateTerms("seller-1", "HYBRID", new BigDecimal("2.5"),
                new BigDecimal("499.00"), LocalDate.of(2027, 1, 1), "admin@example.test");
    }

    @Test
    void subscriptionInvoiceGenerationNormalizesRequestedPeriodAndDelegates() {
        var actor = admin();
        when(billing.generateInvoices(LocalDate.of(2027, 1, 18))).thenReturn(3);

        Map<String,Object> result = controller.generateSubscriptionInvoices(
                LocalDate.of(2027, 1, 18), actor);

        assertEquals(LocalDate.of(2027, 1, 1), result.get("periodStart"));
        assertEquals(3, result.get("invoicesCreated"));
        verify(billing).generateInvoices(LocalDate.of(2027, 1, 18));
    }

    @Test
    void subscriptionInvoiceDirectoryPassesOptionalSellerScope() {
        var actor = admin();
        List<Map<String,Object>> expected = List.of(Map.of("invoiceId", "sub-1"));
        when(billing.invoices("seller-1")).thenReturn(expected);

        assertSame(expected, controller.subscriptionInvoices("seller-1", actor));
        verify(billing).invoices("seller-1");
    }

    @Test
    void externalSubscriptionPaymentDelegatesSellerInvoiceAndAdminAttribution() {
        var actor = admin();
        var request = new AdminSellerCommercialController.SubscriptionPaymentRequest("UPI", "UTR-123456");
        Map<String,Object> expected = Map.of("invoiceId", "sub-1", "status", "PAID");
        when(billing.recordExternalPayment("seller-1", "sub-1", "UPI", "UTR-123456", "admin@example.test"))
                .thenReturn(expected);

        assertSame(expected, controller.recordSubscriptionPayment("seller-1", "sub-1", request, actor));
        verify(billing).recordExternalPayment("seller-1", "sub-1", "UPI", "UTR-123456", "admin@example.test");
    }

    @Test
    void nonAdministratorCannotChangeCommercialTermsOrSubscriptionPayments() {
        var seller = new UsernamePasswordAuthenticationToken("seller@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(ApiException.class, () -> controller.updateTerms("seller-1",
                new AdminSellerCommercialController.CommercialTermsRequest(
                        "COMMISSION", BigDecimal.ONE, BigDecimal.ZERO, null), seller));
        assertThrows(ApiException.class, () -> controller.recordSubscriptionPayment("seller-1", "sub-1",
                new AdminSellerCommercialController.SubscriptionPaymentRequest("UPI", "UTR-123456"), seller));
        verifyNoInteractions(terms, billing);
    }
}
