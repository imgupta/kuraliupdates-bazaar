package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.OrderFinancialReadService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderFinancialReadControllerTest {
    private final OrderFinancialReadService financial = mock(OrderFinancialReadService.class);
    private final AuthService auth = mock(AuthService.class);
    private final SellerRepository sellers = mock(SellerRepository.class);
    private final OrderFinancialReadController controller =
            new OrderFinancialReadController(financial, auth, sellers);

    @Test
    void buyerSummaryUsesAuthenticatedBuyerUserIdAndRejectsSellerRole() {
        UserEntity buyer = UserEntity.builder().userId("buyer-1").email("buyer@example.test").build();
        var buyerAuth = new UsernamePasswordAuthenticationToken(buyer, "session",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        Map<String,Object> expected = Map.of("orderId", "order-1", "subtotal", 100);
        when(financial.buyerSummary("order-1", "buyer-1")).thenReturn(expected);

        assertSame(expected, controller.buyerFinancialSummary("order-1", buyerAuth));

        var sellerAuth = new UsernamePasswordAuthenticationToken(buyer, "session",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
        assertThrows(ApiException.class, () -> controller.buyerFinancialSummary("order-1", sellerAuth));
        verify(financial).buyerSummary("order-1", "buyer-1");
    }

    @Test
    void sellerSummaryUsesBearerSessionAndSellerProfileFromStableUserId() {
        UserEntity user = UserEntity.builder().userId("seller-user-1").email("seller@example.test").build();
        SellerEntity seller = SellerEntity.builder().sellerId("seller-1").build();
        when(auth.requireUser("session-token")).thenReturn(user);
        when(auth.requireSessionRole("session-token")).thenReturn("SELLER");
        when(sellers.findByUserId("seller-user-1")).thenReturn(Optional.of(seller));
        Map<String,Object> expected = Map.of("orderId", "order-1", "sellerNet", 90);
        when(financial.sellerSummary("order-1", "seller-1")).thenReturn(expected);

        assertSame(expected, controller.sellerFinancialSummary("order-1", "Bearer session-token"));

        verify(auth).requireUser("session-token");
        verify(auth).requireSessionRole("session-token");
        verify(sellers).findByUserId("seller-user-1");
        verify(financial).sellerSummary("order-1", "seller-1");
    }

    @Test
    void sellerSummaryRejectsMissingBearerWrongRoleAndMissingSellerProfile() {
        assertThrows(ApiException.class, () -> controller.sellerFinancialSummary("order-1", null));
        UserEntity user = UserEntity.builder().userId("seller-user-1").build();
        when(auth.requireUser("session-token")).thenReturn(user);
        when(auth.requireSessionRole("session-token")).thenReturn("BUYER");
        assertThrows(ApiException.class,
                () -> controller.sellerFinancialSummary("order-1", "Bearer session-token"));
        when(auth.requireSessionRole("session-token")).thenReturn("SELLER");
        when(sellers.findByUserId("seller-user-1")).thenReturn(Optional.empty());
        assertThrows(ApiException.class,
                () -> controller.sellerFinancialSummary("order-1", "Bearer session-token"));
        verifyNoInteractions(financial);
    }
}
