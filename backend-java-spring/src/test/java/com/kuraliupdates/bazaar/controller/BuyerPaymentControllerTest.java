package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BuyerPaymentControllerTest {
    private final SellerDirectPaymentService payments = mock(SellerDirectPaymentService.class);
    private final BuyerPaymentController controller = new BuyerPaymentController(payments);

    private UserEntity buyer() {
        return UserEntity.builder().userId("buyer-1").email("buyer@example.test").role("BUYER").build();
    }

    private UsernamePasswordAuthenticationToken buyerAuth() {
        return new UsernamePasswordAuthenticationToken(buyer(), "session-token",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
    }

    @Test
    void paymentOptionsRequireBuyerSessionAndDelegateSellerId() {
        Map<String,Object> expected = Map.of("sellerId", "seller-1", "codEnabled", true, "upiEnabled", true);
        when(payments.buyerPaymentOptions("seller-1")).thenReturn(expected);

        assertSame(expected, controller.paymentOptions("seller-1", buyerAuth()).getBody());
        verify(payments).buyerPaymentOptions("seller-1");
    }

    @Test
    void groupAndSinglePaymentReadsUseAuthenticatedBuyerUserId() {
        List<Map<String,Object>> group = List.of(Map.of("orderId", "order-1"));
        Map<String,Object> payment = Map.of("orderId", "order-1", "paymentStatus", "AWAITING_PAYMENT");
        when(payments.buyerGroupPayments("group-1", "buyer-1")).thenReturn(group);
        when(payments.buyerPayment("order-1", "buyer-1")).thenReturn(payment);

        assertSame(group, controller.groupPayments("group-1", buyerAuth()).getBody());
        assertSame(payment, controller.payment("order-1", buyerAuth()).getBody());
        verify(payments).buyerGroupPayments("group-1", "buyer-1");
        verify(payments).buyerPayment("order-1", "buyer-1");
    }

    @Test
    void utrSubmissionUsesAuthenticatedBuyerEmailAndSubmittedIdempotencyKey() {
        Map<String,Object> expected = Map.of("orderId", "order-1", "paymentStatus", "AWAITING_SELLER_CONFIRMATION");
        when(payments.submitUtr("order-1", "buyer-1", "buyer@example.test", "ABCD123456", "idem-12345678"))
                .thenReturn(expected);

        assertSame(expected, controller.submitUtr("order-1",
                Map.of("utrReference", "ABCD123456", "idempotencyKey", "idem-12345678"), buyerAuth()).getBody());
        verify(payments).submitUtr("order-1", "buyer-1", "buyer@example.test", "ABCD123456", "idem-12345678");
    }

    @Test
    void refundRequestUsesAuthenticatedBuyerIdentity() {
        Map<String,Object> expected = Map.of("orderId", "order-1", "refundStatus", "REQUESTED");
        when(payments.requestRefund("order-1", "buyer-1", "buyer@example.test", "Order issue"))
                .thenReturn(expected);

        assertSame(expected, controller.requestRefund("order-1", Map.of("reason", "Order issue"), buyerAuth()).getBody());
        verify(payments).requestRefund("order-1", "buyer-1", "buyer@example.test", "Order issue");
    }

    @Test
    void issueDirectoryAndCreationUseAuthenticatedBuyerIdentity() {
        List<Map<String,Object>> issues = List.of(Map.of("issueId", "issue-1"));
        Map<String,Object> created = Map.of("issueId", "issue-2", "status", "OPEN");
        when(payments.buyerOrderIssues("buyer-1")).thenReturn(issues);
        when(payments.createIssue("order-1", "buyer-1", "buyer@example.test", "DAMAGED", "Box damaged"))
                .thenReturn(created);

        assertSame(issues, controller.issues(buyerAuth()).getBody());
        var response = controller.issue("order-1",
                Map.of("issueType", "DAMAGED", "description", "Box damaged"), buyerAuth());

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(created, response.getBody());
        verify(payments).buyerOrderIssues("buyer-1");
        verify(payments).createIssue("order-1", "buyer-1", "buyer@example.test", "DAMAGED", "Box damaged");
    }

    @Test
    void nonBuyerOrMalformedPrincipalCannotReadOrMutatePaymentRoutes() {
        var seller = new UsernamePasswordAuthenticationToken(
                UserEntity.builder().userId("seller-1").email("seller@example.test").role("SELLER").build(),
                "session-token", List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(ApiException.class, () -> controller.paymentOptions("seller-1", seller));
        assertThrows(ApiException.class, () -> controller.groupPayments("group-1", seller));
        assertThrows(ApiException.class, () -> controller.payment("order-1", seller));
        assertThrows(ApiException.class, () -> controller.submitUtr("order-1", Map.of(), seller));
        assertThrows(ApiException.class, () -> controller.requestRefund("order-1", Map.of(), seller));
        assertThrows(ApiException.class, () -> controller.issues(seller));
        assertThrows(ApiException.class, () -> controller.issue("order-1", Map.of(), seller));
        verifyNoInteractions(payments);
    }

    @Test
    void missingBuyerAuthenticationReturnsUnauthorized() {
        ApiException error = assertThrows(ApiException.class, () -> controller.issues(null));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(payments);
    }
}
