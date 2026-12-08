package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import java.time.LocalDateTime;
import java.sql.Timestamp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerDirectPaymentServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private UpiIntentLinkFactory upiIntentLinkFactory;
    @Mock private OrderRepository orderRepository;
    @Mock private SellerCommercialLedgerService sellerCommercialLedgerService;
    @InjectMocks private SellerDirectPaymentService service;

    @Test
    void adminDestinationDirectoryRejectsUnsupportedVerificationFilterBeforeDatabaseRead() {
        assertThrows(ApiException.class, () -> service.adminDestinations("UNKNOWN"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void adminOrderIssueDirectoryRejectsUnsupportedStatusBeforeDatabaseRead() {
        assertThrows(ApiException.class, () -> service.adminOrderIssues("PENDING"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void complaintSuspensionPolicyRejectsNonPositiveAndExcessiveThresholdBeforeDatabaseAccess() {
        assertThrows(ApiException.class, () -> service.updateComplaintSuspensionPolicy(null, "admin"));
        assertThrows(ApiException.class, () -> service.updateComplaintSuspensionPolicy(0, "admin"));
        assertThrows(ApiException.class, () -> service.updateComplaintSuspensionPolicy(51, "admin"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void codUpdateRejectsMissingSellerWithoutWritingAuditOrConfiguration() {
        when(jdbc.queryForList(contains("SELECT COD_ENABLED FROM SELLERS"), any(Object[].class)))
                .thenReturn(List.of());

        assertThrows(ApiException.class, () -> service.updateCodEnabled("missing-seller", true, "admin"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void buyerPaymentOptionsRequireAnApprovedOpenSellerAndReturnOnlyEnabledMethods() {
        when(jdbc.queryForMap(contains("FROM SELLERS s"), any(Object[].class)))
                .thenReturn(Map.of("codEnabled", 1, "upiEnabled", 1));

        Map<String,Object> result = service.buyerPaymentOptions("seller-1");

        assertEquals(true, result.get("codEnabled"));
        assertEquals(true, result.get("upiEnabled"));
        verify(jdbc).queryForMap(contains("s.STATUS='APPROVED' AND s.STORE_OPEN=1"), any(Object[].class));
    }

    @Test
    void buyerPaymentViewUsesOrderAndAuthenticatedBuyerCompositeScope() {
        Map<String,Object> payment = new java.util.HashMap<>();
        payment.put("PAYMENT_ID", "payment-1");
        payment.put("ORDER_ID", "order-1");
        payment.put("CHECKOUT_GROUP_ID", "group-1");
        payment.put("EXPECTED_AMOUNT", new BigDecimal("50.00"));
        payment.put("CURRENCY", "INR");
        payment.put("UPI_ID_SNAPSHOT", "seller@upi");
        payment.put("PAYEE_NAME_SNAPSHOT", "Seller");
        payment.put("PAYMENT_STATUS", "AWAITING_PAYMENT");
        payment.put("REFUND_STATUS", "NOT_REQUESTED");
        when(jdbc.queryForMap(contains("WHERE p.ORDER_ID=? AND p.BUYER_USER_ID=?"), any(Object[].class)))
                .thenReturn(payment);
        when(upiIntentLinkFactory.create("payment-1", "order-1", new BigDecimal("50.00"),
                "seller@upi", "Seller")).thenReturn("upi://pay?pa=seller@upi");

        Map<String,Object> result = service.buyerPayment("order-1", "buyer-1");

        assertEquals("order-1", result.get("orderId"));
        assertEquals("upi://pay?pa=seller@upi", result.get("upiIntentUri"));
        verify(jdbc).queryForMap(contains("WHERE p.ORDER_ID=? AND p.BUYER_USER_ID=?"), any(Object[].class));
    }

    @Test
    void buyerGroupPaymentDirectoryUsesCheckoutGroupAndBuyerIdentity() {
        lenient().when(jdbc.queryForList(contains("EXPIRES_AT<? FOR UPDATE SKIP LOCKED"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbc.queryForList(contains("SELECT ORDER_ID FROM ORDER_SELLER_PAYMENTS WHERE CHECKOUT_GROUP_ID=? AND BUYER_USER_ID=?"),
                any(Object[].class))).thenReturn(List.of());

        assertTrue(service.buyerGroupPayments("group-1", "buyer-1").isEmpty());

        verify(jdbc).queryForList(contains("CHECKOUT_GROUP_ID=? AND BUYER_USER_ID=?"), any(Object[].class));
    }

    @Test
    void buyerOrderIssuesAreScopedToAuthenticatedBuyerUserId() {
        when(jdbc.queryForList(contains("FROM ORDER_ISSUES i WHERE i.BUYER_USER_ID=?"), any(Object[].class)))
                .thenReturn(List.of(Map.of("issueId", "issue-1")));

        var result = service.buyerOrderIssues("buyer-1");

        assertEquals(1, result.size());
        verify(jdbc).queryForList(contains("WHERE i.BUYER_USER_ID=?"), any(Object[].class));
    }

    @Test
    void buyerUtrSubmissionRejectsInvalidReferenceOrIdempotencyKeyBeforeDatabaseAccess() {
        assertThrows(ApiException.class, () -> service.submitUtr("order-1", "buyer-1",
                "buyer@example.test", "bad", "idem-12345678"));
        assertThrows(ApiException.class, () -> service.submitUtr("order-1", "buyer-1",
                "buyer@example.test", "ABC123456", "bad"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void buyerIssueCreationRejectsUnsupportedTypeBeforeAnyWrite() {
        when(jdbc.queryForList(contains("SELECT ORDER_ID,SELLER_ID FROM ORDERS WHERE ORDER_ID=? AND BUYER_USER_ID=?"),
                any(Object[].class))).thenReturn(List.of(Map.of("ORDER_ID", "order-1", "SELLER_ID", "seller-1")));

        assertThrows(ApiException.class, () -> service.createIssue("order-1", "buyer-1",
                "buyer@example.test", "UNSUPPORTED", "Problem details"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void createsSellerOwnedPaymentFromVerifiedActiveDestinationAndSnapshotsAmount() {
        when(jdbc.queryForMap(anyString(), any(Object[].class)))
                .thenReturn(Map.of("UPI_ID", "store@okaxis", "PAYEE_NAME", "Kurali Store"));
        SellerEntity seller = SellerEntity.builder().sellerId("SELLER-1").status("APPROVED").build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").seller(seller)
                .buyerEmail("buyer@example.test").paymentMethod("UPI")
                .totalAmount(new BigDecimal("125.50")).build();

        service.createForOrder(order, "USER-BUYER-1");

        assertEquals("PENDING_UPI", order.getPaymentStatus());
        verify(jdbc).update(contains("INSERT INTO ORDER_SELLER_PAYMENTS"), any(Object[].class));
        verify(jdbc).update(contains("UPDATE ORDERS SET PAYMENT_STATUS='PENDING_UPI'"), eq("ORDER-1"));
    }

    @Test
    void refusesToCreatePaymentWhenSellerDestinationIsNotVerifiedAndActive() {
        when(jdbc.queryForMap(anyString(), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));
        SellerEntity seller = SellerEntity.builder().sellerId("SELLER-2").status("APPROVED").build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-2").seller(seller)
                .paymentMethod("UPI").totalAmount(BigDecimal.TEN).build();

        ApiException error = assertThrows(ApiException.class, () -> service.createForOrder(order, "USER-BUYER-2"));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(contains("INSERT INTO ORDER_SELLER_PAYMENTS"), any(Object[].class));
    }

    @Test
    void lateSellerUpiConfirmationAccruesCommissionForAlreadyDeliveredOrder() {
        LocalDateTime expiry=LocalDateTime.now().plusHours(2);
        when(jdbc.queryForMap(contains("SELECT * FROM ORDER_SELLER_PAYMENTS"),any(Object[].class)))
                .thenReturn(Map.of("PAYMENT_ID","PAY-1","ORDER_ID","ORDER-1","SELLER_ID","SELLER-1",
                        "PAYMENT_STATUS","AWAITING_SELLER_CONFIRMATION","EXPIRES_AT",Timestamp.valueOf(expiry)));
        when(jdbc.queryForList(contains("FOR UPDATE SKIP LOCKED"),any(Object[].class))).thenReturn(java.util.List.of());
        when(jdbc.queryForList(contains("FROM ORDER_SELLER_PAYMENTS p WHERE p.SELLER_ID"),any(Object[].class)))
                .thenReturn(java.util.List.of(Map.of("paymentId","PAY-1","paymentStatus","PAYMENT_CONFIRMED")));
        SellerEntity seller=SellerEntity.builder().sellerId("SELLER-1").build();
        OrderEntity delivered=OrderEntity.builder().orderId("ORDER-1").seller(seller)
                .status("DELIVERED").paymentMethod("UPI").paymentStatus("PAID").build();
        when(orderRepository.findById("ORDER-1")).thenReturn(java.util.Optional.of(delivered));

        service.sellerDecision("SELLER-1","PAY-1",true,null,"seller@example.test");

        verify(sellerCommercialLedgerService).accrueCommission(eq(delivered),any());
    }

    @Test
    void expirySweepUsesLockedRowsAndAuditsOnlySuccessfullyExpiredPayments() {
        when(jdbc.queryForList(contains("FOR UPDATE SKIP LOCKED"), any(Object[].class)))
                .thenReturn(java.util.List.of(Map.of(
                        "PAYMENT_ID", "PAY-EXP-1",
                        "ORDER_ID", "ORDER-EXP-1",
                        "SELLER_ID", "SELLER-EXP-1",
                        "PAYMENT_STATUS", "AWAITING_SELLER_CONFIRMATION")));
        when(jdbc.update(contains("UPDATE ORDER_SELLER_PAYMENTS SET PAYMENT_STATUS='PAYMENT_EXPIRED'"), any(Object[].class)))
                .thenReturn(1);
        when(jdbc.update(contains("UPDATE ORDERS SET PAYMENT_STATUS='PAYMENT_EXPIRED'"), any(Object[].class)))
                .thenReturn(1);
        when(jdbc.update(contains("INSERT INTO SELLER_PAYMENT_AUDIT"), any(Object[].class)))
                .thenReturn(1);

        int expired = service.expirePendingPaymentsBatch();

        assertEquals(1, expired);
        verify(jdbc).queryForList(contains("FOR UPDATE SKIP LOCKED"), any(Object[].class));
        verify(jdbc).update(contains("UPDATE ORDERS SET PAYMENT_STATUS='PAYMENT_EXPIRED'"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO SELLER_PAYMENT_AUDIT"), any(Object[].class));
    }


    @Test
    void sellerFaultAfterPickupAutomaticallyRequestsTheFullConfirmedPaymentAmount() {
        when(jdbc.queryForList(contains("FROM ORDER_SELLER_PAYMENTS WHERE ORDER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenReturn(java.util.List.of(Map.of(
                        "PAYMENT_ID", "PAY-SELLER-FAULT",
                        "SELLER_ID", "SELLER-1",
                        "PAYMENT_STATUS", "PAYMENT_CONFIRMED",
                        "REFUND_STATUS", "NOT_REQUESTED",
                        "EXPECTED_AMOUNT", new BigDecimal("560.00"))));

        service.requestFullRefundForSellerFault("ORDER-SELLER-FAULT", "seller-user-1");

        verify(jdbc).update(contains("REFUND_STATUS='REQUESTED'"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO SELLER_PAYMENT_AUDIT"), any(Object[].class));
    }

    @Test
    void sellerCannotRejectMandatoryFullRefundForPostPickupSellerFault() {
        when(jdbc.queryForMap(contains("WHERE PAYMENT_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenReturn(Map.of(
                        "PAYMENT_ID", "PAY-SELLER-FAULT",
                        "ORDER_ID", "ORDER-SELLER-FAULT",
                        "SELLER_ID", "SELLER-1",
                        "REFUND_STATUS", "REQUESTED",
                        "REFUND_REASON", "Automatic full refund: seller-caused cancellation after rider pickup"));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerRefund("SELLER-1", "PAY-SELLER-FAULT", "REJECT",
                        null, "seller rejects", "seller-user-1"));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void sellerCannotReadOrMutateAnotherStoresPayment() {
        when(jdbc.queryForMap(contains("WHERE PAYMENT_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerDecision("SELLER-OTHER", "PAY-OWNERSHIP", true, null, "seller@example.test"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void sellerCannotRecordRefundAgainstAnotherStoresPayment() {
        when(jdbc.queryForMap(contains("WHERE PAYMENT_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerRefund("SELLER-OTHER", "PAY-OWNERSHIP", "COMPLETE",
                        "UPI", "UTR-123456", "seller@example.test"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

}
