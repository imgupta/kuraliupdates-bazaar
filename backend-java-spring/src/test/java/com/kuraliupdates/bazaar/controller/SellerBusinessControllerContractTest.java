package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerBusinessControllerContractTest {
    private final AuthService authService = mock(AuthService.class);
    private final SellerRepository sellers = mock(SellerRepository.class);
    private final SellerSubscriptionBillingService subscriptionBilling = mock(SellerSubscriptionBillingService.class);
    private final SellerCommercialReadService commercialRead = mock(SellerCommercialReadService.class);
    private final SellerPurchaseInvoiceDirectoryService invoiceDirectory = mock(SellerPurchaseInvoiceDirectoryService.class);
    private final SellerPurchaseInvoiceReadService invoiceRead = mock(SellerPurchaseInvoiceReadService.class);
    private final SellerPurchaseInvoiceReviewService invoiceReview = mock(SellerPurchaseInvoiceReviewService.class);
    private final SellerPurchaseInvoiceInventoryService invoiceInventory = mock(SellerPurchaseInvoiceInventoryService.class);
    private final SellerPurchaseInvoiceIngestionService invoiceIngestion = mock(SellerPurchaseInvoiceIngestionService.class);
    private final SellerBusinessController controller = new SellerBusinessController(authService, sellers,
            subscriptionBilling, commercialRead, invoiceDirectory, invoiceRead, invoiceReview,
            invoiceInventory, invoiceIngestion);

    @Test
    void subscriptionInvoiceHistoryUsesOnlyTheAuthenticatedSellerProfile() {
        UserEntity user = UserEntity.builder().userId("user-1").email("seller@example.test")
                .name("Seller").role("SELLER").build();
        SellerEntity seller = SellerEntity.builder().sellerId("seller-1").userId("user-1").build();
        List<Map<String,Object>> expected = List.of(Map.of("invoiceId", "sub-1", "status", "ISSUED"));
        when(authService.requireUser("seller-session")).thenReturn(user);
        when(authService.requireSessionRole("seller-session")).thenReturn("SELLER");
        when(sellers.findByUserId("user-1")).thenReturn(Optional.of(seller));
        when(subscriptionBilling.invoices("seller-1")).thenReturn(expected);

        assertSame(expected, controller.subscriptionInvoices("Bearer seller-session"));

        verify(authService).requireUser("seller-session");
        verify(authService).requireSessionRole("seller-session");
        verify(sellers).findByUserId("user-1");
        verify(subscriptionBilling).invoices("seller-1");
    }

    @Test
    void subscriptionInvoiceHistoryRejectsBuyerRoleBeforeSellerDirectoryOrInvoiceRead() {
        UserEntity user = UserEntity.builder().userId("user-1").email("buyer@example.test")
                .name("Buyer").role("BUYER").build();
        when(authService.requireUser("buyer-session")).thenReturn(user);
        when(authService.requireSessionRole("buyer-session")).thenReturn("BUYER");

        ApiException error = assertThrows(ApiException.class,
                () -> controller.subscriptionInvoices("Bearer buyer-session"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(sellers, subscriptionBilling);
    }

    @Test
    void subscriptionInvoiceHistoryRejectsMissingSellerProfile() {
        UserEntity user = UserEntity.builder().userId("user-1").email("seller@example.test")
                .name("Seller").role("SELLER").build();
        when(authService.requireUser("seller-session")).thenReturn(user);
        when(authService.requireSessionRole("seller-session")).thenReturn("SELLER");
        when(sellers.findByUserId("user-1")).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class,
                () -> controller.subscriptionInvoices("Bearer seller-session"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(subscriptionBilling);
    }
}
