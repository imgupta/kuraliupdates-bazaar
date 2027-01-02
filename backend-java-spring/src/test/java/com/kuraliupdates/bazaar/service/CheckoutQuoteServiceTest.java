package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.*;
import com.kuraliupdates.bazaar.entity.*;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutQuoteServiceTest {
    @Mock ProductRepository products;
    @Mock OrderService orders;
    @Mock DeliveryConfigurationService delivery;
    @Mock GoogleRoutesService routes;
    @Mock JdbcTemplate jdbc;
    @InjectMocks CheckoutQuoteService quotes;
    private final UserEntity buyer = UserEntity.builder().userId("buyer").build();

    private ProductEntity product(String id, String sellerId, String price, String freeAt) {
        var seller = SellerEntity.builder().sellerId(sellerId).status("APPROVED").storeOpen(true)
                .minOrderForFreeDelivery(new BigDecimal(freeAt)).build();
        var product = ProductEntity.builder().productId(id).seller(seller).stock(5)
                .sellerPrice(new BigDecimal(price)).effectivePrice(new BigDecimal(price)).build();
        when(products.findById(id)).thenReturn(Optional.of(product));
        return product;
    }

    @Test
    void readOnlyDeliveryAllocatesBeforeApplyingIndividualFreeDeliveryThresholds() throws Exception {
        assertTrue(CheckoutQuoteService.class.getMethod("preview", CheckoutQuote.Request.class, UserEntity.class)
                .getAnnotation(Transactional.class).readOnly());
        var one = product("rice", "a", "50.00", "100.00");
        var two = product("tea", "b", "50.00", "200.00");
        when(orders.quoteBuyerPlatformFee(2)).thenReturn(new BigDecimal("4.00"));
        when(routes.calculateCombinedRouteKm(anyList())).thenReturn(new BigDecimal("2.50"));
        when(delivery.maxRouteKm()).thenReturn(BigDecimal.TEN);
        when(delivery.customerBaseFee()).thenReturn(new BigDecimal("20.00"));
        when(delivery.customerPerKmFee()).thenReturn(new BigDecimal("2.00"));

        var quote = quotes.preview(new CheckoutQuote.Request(List.of(new OrderItemRequest("tea",1,null),
                new OrderItemRequest("rice",2,null)), "DELIVERY", 30.0, 76.5), buyer);

        assertEquals(new BigDecimal("150.00"), quote.subtotal());
        assertEquals(new BigDecimal("8.33"), quote.deliveryFee());
        assertEquals(new BigDecimal("4.00"), quote.buyerPlatformFee());
        assertEquals(new BigDecimal("162.33"), quote.totalAmount());
        assertEquals(Map.of("a",new BigDecimal("102.00"),"b",new BigDecimal("60.33")), quote.sellerTotals());
        assertEquals(5, one.getStock());
        assertEquals(5, two.getStock());
        verify(orders).validateSellerDeliveryRadius(one.getSeller(),30.0,76.5);
        verify(orders).validateSellerDeliveryRadius(two.getSeller(),30.0,76.5);
        verify(products).findById("rice");
        verify(products).findById("tea");
        verifyNoMoreInteractions(products, orders);
        verifyNoInteractions(jdbc);
    }

    @Test
    void pickupSkipsRoutingAndRejectsStaleItemOrSellerAmountsBeforeCommit() {
        var product = product("rice","a","40.00","100.00");
        when(delivery.isStorePickupEnabled()).thenReturn(true);
        when(orders.quoteBuyerPlatformFee(1)).thenReturn(BigDecimal.ZERO);
        var quote = quotes.preview(new CheckoutQuote.Request(List.of(new OrderItemRequest("rice",1,null)),
                "STORE_PICKUP",null,null),buyer);
        assertEquals(0, quote.deliveryFee().signum());
        assertEquals(new BigDecimal("40.00"),quote.totalAmount());
        verifyNoInteractions(routes,jdbc);
        verifyNoMoreInteractions(orders);

        var line = OrderItemEntity.builder().product(product).quantity(1).totalPrice(new BigDecimal("40.00")).build();
        var order = OrderEntity.builder().seller(product.getSeller()).subtotal(new BigDecimal("40.00"))
                .deliveryFee(BigDecimal.ZERO).totalAmount(new BigDecimal("40.00")).items(List.of(line)).build();
        quote.verify(List.of(new OrderPlacementResponse(OrderResponse.from(order),"")));
        line.setTotalPrice(new BigDecimal("39.99"));
        var changed = assertThrows(ApiException.class, () ->
                quote.verify(List.of(new OrderPlacementResponse(OrderResponse.from(order),""))));
        assertEquals(HttpStatus.CONFLICT, changed.getStatus());
        line.setTotalPrice(new BigDecimal("40.00"));
        order.setTotalAmount(new BigDecimal("42.00"));
        assertThrows(ApiException.class, () -> quote.verify(List.of(new OrderPlacementResponse(OrderResponse.from(order),""))));
    }

    @Test
    void disabledPickupRejectsBeforeReadingStock() {
        var request = new CheckoutQuote.Request(List.of(new OrderItemRequest("rice",1,null)),
                "STORE_PICKUP",null,null);
        assertThrows(ApiException.class, () -> quotes.preview(request, buyer));
        verifyNoInteractions(products,orders,routes,jdbc);
    }

    @Test
    void roundedSellerSharesNeverProduceANegativeLastCharge() {
        var charge = new BigDecimal("0.02");
        var remaining = charge;
        for (int i = 0; i < 4; i++) {
            var share = DeliveryEconomicsCalculator.deliveryShare(charge, remaining, BigDecimal.ONE,
                    BigDecimal.valueOf(4), i == 3);
            assertEquals(i < 2 ? new BigDecimal("0.01") : new BigDecimal("0.00"), share);
            remaining = remaining.subtract(share);
        }
        assertEquals(0, remaining.signum());
    }

    @Test
    void duplicateProductLinesCannotBypassTheStockCheck() {
        var item = new OrderItemRequest("rice", 1, null);
        var rice = product("rice", "seller", "10", "50");
        rice.setStock(1);
        assertThrows(ApiException.class, () -> quotes.preview(new CheckoutQuote.Request(
                List.of(item, item), "DELIVERY", 30.0, 76.5), buyer));
        assertEquals(1, rice.getStock());
        verifyNoInteractions(routes);
    }
}
