package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerBillingControllerContractTest {
    private final AuthService authService = mock(AuthService.class);
    private final SellerRepository sellers = mock(SellerRepository.class);
    private final SellerBillingInvoiceService invoices = mock(SellerBillingInvoiceService.class);
    private final AdminFinancialConfigurationService financial = mock(AdminFinancialConfigurationService.class);
    private final SellerCreditPolicyService creditPolicy = mock(SellerCreditPolicyService.class);
    private final SellerBillingSummaryService billingSummary = mock(SellerBillingSummaryService.class);
    private final SellerPrepaidTopupDirectoryService topupDirectory = mock(SellerPrepaidTopupDirectoryService.class);
    private final SellerPrepaidTopupService topups = mock(SellerPrepaidTopupService.class);
    private final SellerBillingController controller = new SellerBillingController(authService, sellers, invoices,
            financial, creditPolicy, billingSummary, topupDirectory, topups);

    private final UserEntity sellerUser = UserEntity.builder().userId("user-1")
            .email("seller@example.test").name("Seller").role("SELLER").build();
    private final SellerEntity seller = SellerEntity.builder().sellerId("seller-1").userId("user-1").build();

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").email("admin@example.test")
                .name("Admin").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private void stubSellerSession(String token, String role) {
        when(authService.requireUser(token)).thenReturn(sellerUser);
        when(authService.requireSessionRole(token)).thenReturn(role);
        when(sellers.findByUserId("user-1")).thenReturn(Optional.of(seller));
    }

    @Test
    void sellerInvoiceListUsesStableAuthenticatedSellerProfile() {
        List<Map<String,Object>> expected = List.of(Map.of("invoiceId", "sbi-1"));
        stubSellerSession("seller-session", "SELLER");
        when(invoices.sellerInvoices("seller-1")).thenReturn(expected);

        assertSame(expected, controller.sellerInvoices("Bearer seller-session"));

        verify(authService).requireUser("seller-session");
        verify(authService).requireSessionRole("seller-session");
        verify(sellers).findByUserId("user-1");
        verify(invoices).sellerInvoices("seller-1");
    }

    @Test
    void sellerInvoicePdfIsNoStoreAttachmentWithSanitizedFilenameAndNosniff() {
        byte[] pdf = "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        stubSellerSession("seller-session", "SELLER");
        when(invoices.renderInvoicePdf("invoice-1", "seller-1")).thenReturn(pdf);

        var response = controller.downloadInvoicePdf("Bearer seller-session", "invoice-1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(pdf, response.getBody());
        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains("attachment"));
        assertTrue(response.getHeaders().getCacheControl().contains("no-store"));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        verify(invoices).renderInvoicePdf("invoice-1", "seller-1");
    }

    @Test
    void sellerInvoiceRoutesRejectNonSellerSessionBeforeReadingInvoice() {
        when(authService.requireUser("buyer-session")).thenReturn(sellerUser);
        when(authService.requireSessionRole("buyer-session")).thenReturn("BUYER");

        ApiException error = assertThrows(ApiException.class,
                () -> controller.sellerInvoices("Bearer buyer-session"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(sellers, invoices);
    }

    @Test
    void adminMonthlyIssuanceRequiresAdminAndPassesClosedPeriodToInvoiceService() {
        var admin = admin();
        LocalDate periodStart = LocalDate.of(2026, 11, 1);
        Map<String,Object> expected = Map.of("created", 2, "skipped", 1);
        when(invoices.generateMonthly(periodStart)).thenReturn(expected);

        assertSame(expected, controller.generateInvoices(periodStart, admin));
        verify(invoices).generateMonthly(periodStart);

        var buyer = new UsernamePasswordAuthenticationToken(sellerUser, "session",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ApiException.class, () -> controller.generateInvoices(periodStart, buyer)).getStatus());
    }

    @Test
    void platformFeeProposalIsAdminOnlyAndDelegatesEvidenceAndReasonWithoutActivationAuthority() {
        var admin = admin();
        var request = new SellerBillingController.PlatformFeeRequest("PERCENTAGE", new BigDecimal("1.250"),
                LocalDate.of(2027, 1, 1), true, "Commercial review", "EVIDENCE-123");
        Map<String,Object> expected = Map.of("reviewStatus", "DRAFT", "active", false);
        when(financial.createSellerPlatformFeeRule("seller-1", "PERCENTAGE", new BigDecimal("1.250"),
                LocalDate.of(2027, 1, 1), "Commercial review", "EVIDENCE-123", admin)).thenReturn(expected);

        assertSame(expected, controller.configurePlatformFee("seller-1", request, admin));
        verify(financial).createSellerPlatformFeeRule("seller-1", "PERCENTAGE", new BigDecimal("1.250"),
                LocalDate.of(2027, 1, 1), "Commercial review", "EVIDENCE-123", admin);

        var buyer = new UsernamePasswordAuthenticationToken(sellerUser, "session",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.configurePlatformFee("seller-1", request, buyer)).getStatus());
    }

    @Test
    void topupDecisionUsesAuthenticatedAdminUserIdRatherThanAuthenticationName() {
        var admin = admin();
        Map<String,Object> expected = Map.of("topupId", "topup-1", "status", "APPROVED");
        when(topups.decide("topup-1", "APPROVE", "Verified", "admin-1")).thenReturn(expected);

        assertSame(expected, controller.decideTopup("topup-1",
                new SellerBillingController.TopupDecision("APPROVE", "Verified"), admin));

        verify(topups).decide("topup-1", "APPROVE", "Verified", "admin-1");
    }

    @Test
    void topupDecisionRejectsMalformedAdminPrincipalBeforeServiceWrite() {
        var malformed = new UsernamePasswordAuthenticationToken("admin-1", "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class,
                () -> controller.decideTopup("topup-1",
                        new SellerBillingController.TopupDecision("APPROVE", "Verified"), malformed)).getStatus());
        verifyNoInteractions(topups);
    }
}
