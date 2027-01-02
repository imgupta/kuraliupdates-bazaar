package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import com.kuraliupdates.bazaar.service.SellerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerPaymentControllerTest {
    private final SellerService sellerService = mock(SellerService.class);
    private final SellerDirectPaymentService payments = mock(SellerDirectPaymentService.class);
    private final SellerPaymentController controller = new SellerPaymentController(sellerService, payments);
    private final SellerEntity seller = SellerEntity.builder().sellerId("seller-1")
            .userId("user-1").email("seller@example.test").build();

    private void stubSeller(String authorization) {
        when(sellerService.getCurrentSeller(authorization.substring(7).trim())).thenReturn(seller);
    }

    @Test
    void destinationReadAndSaveUseResolvedSellerAndSellerEmailAsActor() {
        stubSeller("Bearer seller-session");
        Map<String,Object> destination = Map.of("upiId", "seller@upi", "status", "VERIFIED");
        Map<String,Object> saved = Map.of("upiId", "new@upi", "status", "PENDING");
        when(payments.destination("seller-1")).thenReturn(destination);
        when(payments.saveSellerDestination(seller, "new@upi", "Seller Name", "seller@example.test"))
                .thenReturn(saved);

        assertSame(destination, controller.destination("Bearer seller-session").getBody());
        assertSame(saved, controller.saveDestination("Bearer seller-session",
                Map.of("upiId", "new@upi", "payeeName", "Seller Name")).getBody());

        verify(payments).destination("seller-1");
        verify(payments).saveSellerDestination(seller, "new@upi", "Seller Name", "seller@example.test");
    }

    @Test
    void complaintsListAndSummaryUseOnlyResolvedSellerId() {
        stubSeller("Bearer seller-session");
        List<Map<String,Object>> complaints = List.of(Map.of("issueId", "issue-1"));
        Map<String,Object> summary = Map.of("open", 1, "overdue", 0);
        when(payments.sellerOrderIssues("seller-1")).thenReturn(complaints);
        when(payments.sellerComplaintSummary("seller-1")).thenReturn(summary);

        assertSame(complaints, controller.complaints("Bearer seller-session").getBody());
        assertSame(summary, controller.complaintSummary("Bearer seller-session").getBody());

        verify(payments).sellerOrderIssues("seller-1");
        verify(payments).sellerComplaintSummary("seller-1");
    }

    @Test
    void complaintResponseUsesResolvedSellerAndSellerEmailAsAuditActor() {
        stubSeller("Bearer seller-session");
        Map<String,Object> expected = Map.of("issueId", "issue-1", "sellerResponse", "We will replace the item");
        when(payments.respondToSellerIssue("seller-1", "issue-1", "We will replace the item",
                "seller@example.test")).thenReturn(expected);

        assertSame(expected, controller.respondToComplaint("Bearer seller-session", "issue-1",
                Map.of("response", "We will replace the item")).getBody());

        verify(payments).respondToSellerIssue("seller-1", "issue-1", "We will replace the item",
                "seller@example.test");
    }

    @Test
    void paymentListAndDecisionAreScopedToResolvedSeller() {
        stubSeller("Bearer seller-session");
        List<Map<String,Object>> list = List.of(Map.of("paymentId", "PAY-1"));
        Map<String,Object> decision = Map.of("paymentId", "PAY-1", "paymentStatus", "PAYMENT_CONFIRMED");
        when(payments.sellerPayments("seller-1")).thenReturn(list);
        when(payments.sellerDecision("seller-1", "PAY-1", true, "", "seller@example.test", "a".repeat(64)))
                .thenReturn(decision);

        assertSame(list, controller.payments("Bearer seller-session").getBody());
        assertSame(decision, controller.decide("Bearer seller-session", "PAY-1",
                Map.of("confirm", true, "submissionRevision", "a".repeat(64))).getBody());

        verify(payments).sellerPayments("seller-1");
        verify(payments).sellerDecision("seller-1", "PAY-1", true, "", "seller@example.test", "a".repeat(64));
    }

    @Test
    void sellerRefundPassesOnlyResolvedSellerAndRequestedRefundAction() {
        stubSeller("Bearer seller-session");
        Map<String,Object> expected = Map.of("paymentId", "PAY-1", "refundStatus", "INITIATED");
        when(payments.sellerRefund("seller-1", "PAY-1", "INITIATE", "BANK-REF-1",
                "Seller accepted refund", "seller@example.test")).thenReturn(expected);

        assertSame(expected, controller.refund("Bearer seller-session", "PAY-1",
                Map.of("action", "INITIATE", "reference", "BANK-REF-1",
                        "reason", "Seller accepted refund")).getBody());

        verify(payments).sellerRefund("seller-1", "PAY-1", "INITIATE", "BANK-REF-1",
                "Seller accepted refund", "seller@example.test");
    }

    @Test
    void missingOrInvalidSellerSessionStopsBeforeAnyPaymentServiceCall() {
        doThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized"))
                .when(sellerService).getCurrentSeller(null);
        assertThrows(ResponseStatusException.class, () -> controller.destination(null));

        doThrow(new ApiException(HttpStatus.UNAUTHORIZED, "Unauthorized"))
                .when(sellerService).getCurrentSeller("bad-token");
        ApiException invalidSession = assertThrows(ApiException.class,
                () -> controller.payments("Bearer bad-token"));
        assertEquals(HttpStatus.UNAUTHORIZED, invalidSession.getStatus());

        verifyNoInteractions(payments);
    }

    @Test
    void invalidDecisionContractNeverCallsPaymentService() {
        stubSeller("Bearer seller-session");
        String valid = "a".repeat(64);
        for (Map<String,Object> body : List.<Map<String,Object>>of(
                Map.of("submissionRevision", valid, "reason", "fixture"),
                Map.of("submissionRevision", valid, "confirm", "true", "reason", "fixture"),
                Map.of("submissionRevision", valid, "confirm", 0, "reason", "fixture"),
                Map.of("confirm", true), Map.of("confirm", false, "submissionRevision", 42),
                Map.of("confirm", true, "submissionRevision", "z".repeat(64)),
                Map.of("confirm", true, "submissionRevision", "a".repeat(63)))) {
            var error = assertThrows(ApiException.class,
                    () -> controller.decide("Bearer seller-session", "PAY-1", body));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        }
        verifyNoInteractions(payments);
    }
}
