package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerReturnService;
import com.kuraliupdates.bazaar.service.SellerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerReturnControllerTest {
    private final SellerReturnService returns = mock(SellerReturnService.class);
    private final SellerService sellers = mock(SellerService.class);
    private final SellerReturnController controller = new SellerReturnController(returns, sellers);

    private UserEntity user(String id, String email, String role) {
        return UserEntity.builder().userId(id).email(email).role(role).build();
    }

    private UsernamePasswordAuthenticationToken auth(UserEntity user, String role) {
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void buyerReturnRequestAndEligibilityUseAuthenticatedBuyerIdentity() {
        UserEntity buyer = user("buyer-1", "buyer@example.test", "BUYER");
        var auth = auth(buyer, "BUYER");
        when(returns.request("order-1", "item-1", 1, "Damaged", buyer))
                .thenReturn(Map.of("returnId", "return-1"));
        when(returns.buyerReturnEligibility("order-1", buyer)).thenReturn(List.of(Map.of("itemId", "item-1")));
        when(returns.buyerCases("buyer-1")).thenReturn(List.of(Map.of("returnId", "return-1")));

        assertEquals(HttpStatus.CREATED, controller.request("order-1",
                Map.of("itemId", "item-1", "quantity", 1, "reason", "Damaged"), auth).getStatusCode());
        assertEquals(1, controller.returnEligibility("order-1", auth).getBody().size());
        assertEquals(1, controller.buyerReturns(auth).getBody().size());
        verify(returns).request("order-1", "item-1", 1, "Damaged", buyer);
        verify(returns).buyerReturnEligibility("order-1", buyer);
        verify(returns).buyerCases("buyer-1");
    }

    @Test
    void sellerDecisionRequiresExplicitBooleanAndUsesAuthenticatedSellerProfile() {
        SellerEntity seller = SellerEntity.builder().sellerId("seller-1").userId("seller-user-1").build();
        when(sellers.getCurrentSeller("session-token")).thenReturn(seller);
        when(returns.sellerDecision("seller-1", "return-1", true, "Evidence reviewed", "seller-user-1"))
                .thenReturn(Map.of("returnId", "return-1", "status", "APPROVED"));

        var response = controller.decision("return-1",
                Map.of("approve", "true", "reason", "Evidence reviewed"), "Bearer session-token");

        assertEquals("APPROVED", response.getBody().get("status"));
        assertThrows(ApiException.class,
                () -> controller.decision("return-1", Map.of("reason", "Missing decision"), "Bearer session-token"));
        assertThrows(ApiException.class,
                () -> controller.decision("return-1", Map.of("approve", "yes"), "Bearer session-token"));
        verify(returns, times(1)).sellerDecision("seller-1", "return-1", true,
                "Evidence reviewed", "seller-user-1");
    }

    @Test
    void sellerReceiptRefundAndDirectoryUseSessionResolvedSellerId() {
        SellerEntity seller = SellerEntity.builder().sellerId("seller-1").userId("seller-user-1").build();
        when(sellers.getCurrentSeller("session-token")).thenReturn(seller);
        when(returns.sellerCases("seller-1")).thenReturn(List.of(Map.of("returnId", "return-1")));
        when(returns.sellerConfirmReceipt("seller-1", "return-1", 1, "GOOD", "Received", "seller-user-1"))
                .thenReturn(Map.of("status", "RECEIVED"));
        when(returns.sellerRefund("seller-1", "return-1", "COMPLETE", "UPI", "REF1234", "seller-user-1"))
                .thenReturn(Map.of("status", "REFUNDED"));

        assertEquals(1, controller.sellerReturns("Bearer session-token").getBody().size());
        assertEquals("RECEIVED", controller.receipt("return-1",
                Map.of("acceptedQuantity", 1, "condition", "GOOD", "note", "Received"),
                "Bearer session-token").getBody().get("status"));
        assertEquals("REFUNDED", controller.refund("return-1",
                Map.of("action", "COMPLETE", "method", "UPI", "reference", "REF1234"),
                "Bearer session-token").getBody().get("status"));
    }

    @Test
    void deliveryReturnRoutesRequireDeliveryRoleAndUseAuthenticatedRider() {
        UserEntity rider = user("rider-1", "rider@example.test", "DELIVERY");
        var auth = auth(rider, "DELIVERY");
        when(returns.availablePickupJobs(rider)).thenReturn(List.of(Map.of("returnId", "return-1")));
        when(returns.assigned(rider)).thenReturn(List.of(Map.of("returnId", "return-2")));
        when(returns.claim("return-1", rider)).thenReturn(Map.of("status", "PICKUP_ASSIGNED"));
        when(returns.pickup("return-1", "PICKUP123", rider)).thenReturn(Map.of("status", "PICKED_UP"));
        when(returns.handover("return-1", "HANDOVER123", rider)).thenReturn(Map.of("status", "HANDED_OVER"));

        assertEquals(1, controller.available(auth).getBody().size());
        assertEquals(1, controller.assigned(auth).getBody().size());
        assertEquals("PICKUP_ASSIGNED", controller.claim("return-1", auth).getBody().get("status"));
        assertEquals("PICKED_UP", controller.pickup("return-1", Map.of("reference", "PICKUP123"), auth).getBody().get("status"));
        assertEquals("HANDED_OVER", controller.handover("return-1", Map.of("reference", "HANDOVER123"), auth).getBody().get("status"));
    }

    @Test
    void wrongRolesAndMissingSellerSessionAreRejectedBeforeServiceMutation() {
        var buyer = auth(user("buyer-1", "buyer@example.test", "BUYER"), "BUYER");
        assertThrows(ApiException.class, () -> controller.available(buyer));
        assertThrows(ApiException.class, () -> controller.request("order-1",
                Map.of("itemId", "item-1", "quantity", 1, "reason", "Damaged"), null));
        assertThrows(ApiException.class, () -> controller.sellerReturns(null));
        verifyNoInteractions(returns);
    }
}
