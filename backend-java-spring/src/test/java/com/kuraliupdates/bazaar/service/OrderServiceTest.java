package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.OrderItemRequest;
import com.kuraliupdates.bazaar.dto.order.MultiSellerCheckoutRequest;
import com.kuraliupdates.bazaar.dto.order.PlaceOrderRequest;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock private OrderRepository orderRepository;
    @Mock private SellerRepository sellerRepository;
    @Mock private ProductRepository productRepository;
    @Mock private JdbcTemplate jdbc;
    @Mock private DeliveryConfigurationService deliveryConfigurationService;
    @Mock private GoogleRoutesService googleRoutesService;
    @Mock private SellerDirectPaymentService sellerDirectPaymentService;
    @Mock private SellerCommercialLedgerService sellerCommercialLedgerService;
    @Mock private OrderFinancialSnapshotService orderFinancialSnapshotService;
    @InjectMocks private OrderService orderService;

    @Test
    void quoteBlocksAmbiguousMultiStoreFeesAndRejectsInvalidCounts() {
        when(deliveryConfigurationService.maxSellersPerBatch()).thenReturn(2);
        assertEquals(BigDecimal.ZERO, orderService.quoteBuyerPlatformFee(2));
        when(orderFinancialSnapshotService.buyerPlatformFee()).thenReturn(new BigDecimal("2.00"));
        assertEquals(new BigDecimal("2.00"), orderService.quoteBuyerPlatformFee(1));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> orderService.quoteBuyerPlatformFee(2)).getStatus());
        assertThrows(ApiException.class, () -> orderService.quoteBuyerPlatformFee(3));
    }

    @BeforeEach
    void configureDeliveryPolicyDefaults() {
        lenient().when(orderFinancialSnapshotService.buyerPlatformFee()).thenReturn(BigDecimal.ZERO);
        lenient().when(deliveryConfigurationService.nearbyRadiusKm()).thenReturn(BigDecimal.valueOf(5));
        lenient().when(deliveryConfigurationService.maxRouteKm()).thenReturn(BigDecimal.valueOf(8));
        lenient().when(deliveryConfigurationService.estimatedDeliveryMins()).thenReturn(0);
        lenient().when(deliveryConfigurationService.customerBaseFee()).thenReturn(BigDecimal.valueOf(35));
        lenient().when(deliveryConfigurationService.customerPerKmFee()).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void buyerConfirmedStorePickupAccruesSellerCommissionAfterPaymentAndDelivery() {
        OrderEntity order=OrderEntity.builder().orderId("PICKUP-COMMISSION-1")
                .status("READY_FOR_PICKUP").fulfilmentMode("STORE_PICKUP").buyerUserId("USER-1").deliveryOtp("0042")
                .paymentMethod("COD").paymentStatus("PENDING_COD").build();
        when(orderRepository.findLockedByOrderId("PICKUP-COMMISSION-1")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.confirmStorePickup("PICKUP-COMMISSION-1","0042",buyer());

        assertEquals("DELIVERED",order.getStatus());
        assertEquals("PAID",order.getPaymentStatus());
        verify(sellerCommercialLedgerService).accrueCommission(eq(order),any());
    }

    @Test
    void buyerCannotCompleteStorePickupBeforeSellerConfirmsDirectUpiPayment() {
        OrderEntity order=OrderEntity.builder().orderId("PICKUP-UPI-PENDING")
                .status("READY_FOR_PICKUP").fulfilmentMode("STORE_PICKUP").buyerUserId("USER-1")
                .deliveryOtp("0042").paymentMethod("UPI").paymentStatus("PENDING_UPI").build();
        when(orderRepository.findLockedByOrderId("PICKUP-UPI-PENDING")).thenReturn(Optional.of(order));

        ApiException error=assertThrows(ApiException.class,
                ()->orderService.confirmStorePickup("PICKUP-UPI-PENDING","0042",buyer()));

        assertEquals(HttpStatus.CONFLICT,error.getStatus());
        assertEquals("PENDING_UPI",order.getPaymentStatus());
        verify(orderRepository,never()).save(any());
        verifyNoInteractions(sellerCommercialLedgerService);
    }

    @Test
    void missingBuyerIdentityCannotPlaceSingleSellerOrderBeforeRepositoryAccess() {
        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(null, null));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, jdbc, googleRoutesService);
    }

    @Test
    void missingBuyerIdentityCannotPlaceMultiSellerOrderBeforeRepositoryAccess() {
        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(null, null, null));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, jdbc, googleRoutesService);
    }

    @Test
    void missingBuyerIdentityCannotReadBuyerOrderHistory() {
        ApiException error = assertThrows(ApiException.class,
                () -> orderService.history(null));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(orderRepository, never()).findByBuyerEmail(anyString());
    }

    @Test
    void buyerOrderHistoryUsesAuthenticatedStableUserId() {
        when(orderRepository.findByBuyerUserIdOrderByPlacedAtDesc("USER-1")).thenReturn(List.of());

        var history = orderService.history(buyer());

        assertTrue(history.isEmpty());
        verify(orderRepository).findByBuyerUserIdOrderByPlacedAtDesc("USER-1");
        verifyNoMoreInteractions(orderRepository);
    }

    @Test
    void buyerCancellationRestoresStockAndIsIdempotent() {
        ProductEntity product = ProductEntity.builder().productId("P-CANCEL").stock(3).build();
        var item = com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                .itemId("I-CANCEL").product(product).quantity(2).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-CANCEL")
                .buyerEmail("authenticated@example.test").status("PLACED")
                .paymentStatus("PENDING_COD").items(new java.util.ArrayList<>(List.of(item))).build();
        when(orderRepository.findById("ORD-CANCEL")).thenReturn(Optional.of(order));
        when(orderRepository.findLockedByOrderId("ORD-CANCEL")).thenReturn(Optional.of(order));
        when(productRepository.findLockedByProductId("P-CANCEL")).thenReturn(Optional.of(product));
        when(orderRepository.saveAll(any(Iterable.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = orderService.cancelOrderForBuyer("ORD-CANCEL", buyer());

        assertEquals("CANCELLED", response.status());
        assertEquals("CANCELLED", order.getFulfilmentStatus());
        assertEquals("PENDING_COD", order.getPaymentStatus());
        assertEquals(5, product.getStock());
        orderService.cancelOrderForBuyer("ORD-CANCEL", buyer());
        assertEquals(5, product.getStock());
        verify(productRepository, times(1)).findLockedByProductId("P-CANCEL");
    }

    @Test
    void buyerCannotCancelAnotherBuyersOrder() {
        OrderEntity order = OrderEntity.builder().orderId("ORD-OTHER")
                .buyerEmail("someone-else@example.test").status("PLACED").build();
        when(orderRepository.findById("ORD-OTHER")).thenReturn(Optional.of(order));
        when(orderRepository.findLockedByOrderId("ORD-OTHER")).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.cancelOrderForBuyer("ORD-OTHER", buyer()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verifyNoInteractions(productRepository);
        verify(orderRepository, never()).saveAll(any(Iterable.class));
    }

    @Test
    void paidOrAlreadyFulfilledBuyerOrderCannotBeCancelled() {
        OrderEntity paid = OrderEntity.builder().orderId("ORD-PAID")
                .buyerEmail("authenticated@example.test").status("PLACED")
                .paymentStatus("PAID").build();
        when(orderRepository.findById("ORD-PAID")).thenReturn(Optional.of(paid));
        when(orderRepository.findLockedByOrderId("ORD-PAID")).thenReturn(Optional.of(paid));
        ApiException paidError = assertThrows(ApiException.class,
                () -> orderService.cancelOrderForBuyer("ORD-PAID", buyer()));
        assertEquals(HttpStatus.CONFLICT, paidError.getStatus());

        OrderEntity fulfilled = OrderEntity.builder().orderId("ORD-DONE")
                .buyerEmail("authenticated@example.test").status("READY_FOR_PICKUP")
                .paymentStatus("PENDING_COD").build();
        when(orderRepository.findById("ORD-DONE")).thenReturn(Optional.of(fulfilled));
        when(orderRepository.findLockedByOrderId("ORD-DONE")).thenReturn(Optional.of(fulfilled));
        ApiException fulfilledError = assertThrows(ApiException.class,
                () -> orderService.cancelOrderForBuyer("ORD-DONE", buyer()));
        assertEquals(HttpStatus.CONFLICT, fulfilledError.getStatus());
        verifyNoInteractions(productRepository);
    }

    @Test
    void multiSellerBuyerCancellationRestoresAllGroupStockInDeterministicOrder() {
        ProductEntity p1 = ProductEntity.builder().productId("P-1").stock(1).build();
        ProductEntity p2 = ProductEntity.builder().productId("P-2").stock(4).build();
        OrderEntity first = OrderEntity.builder().orderId("ORD-G1").checkoutGroupId("CHK-1")
                .buyerEmail("authenticated@example.test").status("PLACED").paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-1").product(p1).quantity(2).build()))).build();
        OrderEntity second = OrderEntity.builder().orderId("ORD-G2").checkoutGroupId("CHK-1")
                .buyerEmail("authenticated@example.test").status("ACCEPTED_BY_SELLER").paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-2").product(p2).quantity(3).build()))).build();
        when(orderRepository.findById("ORD-G1")).thenReturn(Optional.of(first));
        when(orderRepository.findLockedByCheckoutGroupId("CHK-1")).thenReturn(List.of(first, second));
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(p1));
        when(productRepository.findLockedByProductId("P-2")).thenReturn(Optional.of(p2));
        when(orderRepository.saveAll(any(Iterable.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = orderService.cancelOrderForBuyer("ORD-G1", buyer());

        assertEquals("CANCELLED", response.status());
        assertEquals("CANCELLED", first.getStatus());
        assertEquals("CANCELLED", first.getFulfilmentStatus());
        assertEquals("PENDING_COD", first.getPaymentStatus());
        assertEquals(3, p1.getStock());
        assertEquals(7, p2.getStock());
        assertEquals("CANCELLED", second.getStatus());
        assertEquals("CANCELLED", second.getFulfilmentStatus());
        assertEquals("PENDING_COD", second.getPaymentStatus());
        var order = inOrder(productRepository);
        order.verify(productRepository).findLockedByProductId("P-1");
        order.verify(productRepository).findLockedByProductId("P-2");
    }

    @Test
    void buyerCancellationRejectsWholeGroupBeforeInventoryChangesWhenOneOrderIsFulfilled() {
        ProductEntity cancellableProduct = ProductEntity.builder().productId("P-CANCEL-1").stock(4).build();
        ProductEntity fulfilledProduct = ProductEntity.builder().productId("P-CANCEL-2").stock(7).build();
        OrderEntity cancellable = OrderEntity.builder().orderId("ORD-GROUP-CANCEL-1").checkoutGroupId("CHK-CANCEL")
                .buyerEmail("authenticated@example.test").status("PLACED").fulfilmentStatus("AWAITING_SELLER_ACCEPTANCE")
                .paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-CANCEL-1").product(cancellableProduct).quantity(2).build()))).build();
        OrderEntity fulfilled = OrderEntity.builder().orderId("ORD-GROUP-CANCEL-2").checkoutGroupId("CHK-CANCEL")
                .buyerEmail("authenticated@example.test").status("READY_FOR_PICKUP").fulfilmentStatus("READY_FOR_PICKUP")
                .paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-CANCEL-2").product(fulfilledProduct).quantity(3).build()))).build();
        when(orderRepository.findById("ORD-GROUP-CANCEL-1")).thenReturn(Optional.of(cancellable));
        when(orderRepository.findLockedByCheckoutGroupId("CHK-CANCEL")).thenReturn(List.of(cancellable, fulfilled));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.cancelOrderForBuyer("ORD-GROUP-CANCEL-1", buyer()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("PLACED", cancellable.getStatus());
        assertEquals("AWAITING_SELLER_ACCEPTANCE", cancellable.getFulfilmentStatus());
        assertEquals("PENDING_COD", cancellable.getPaymentStatus());
        assertEquals("READY_FOR_PICKUP", fulfilled.getStatus());
        assertEquals(4, cancellableProduct.getStock());
        assertEquals(7, fulfilledProduct.getStock());
        verifyNoInteractions(productRepository);
        verify(orderRepository, never()).saveAll(any(Iterable.class));
    }

    @Test
    void buyerCancellationDoesNotRestoreStockAgainForSellerCancelledSuborder() {
        ProductEntity alreadyRestored = ProductEntity.builder().productId("P-OLD").stock(3).build();
        ProductEntity stillReserved = ProductEntity.builder().productId("P-NEW").stock(1).build();
        OrderEntity cancelled = OrderEntity.builder().orderId("ORD-MIX-1").checkoutGroupId("CHK-MIX")
                .buyerEmail("authenticated@example.test").status("CANCELLED").paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-OLD").product(alreadyRestored).quantity(2).build()))).build();
        OrderEntity active = OrderEntity.builder().orderId("ORD-MIX-2").checkoutGroupId("CHK-MIX")
                .buyerEmail("authenticated@example.test").status("PLACED").paymentStatus("PENDING_COD")
                .items(new java.util.ArrayList<>(List.of(com.kuraliupdates.bazaar.entity.OrderItemEntity.builder()
                        .itemId("I-NEW").product(stillReserved).quantity(3).build()))).build();
        when(orderRepository.findById("ORD-MIX-1")).thenReturn(Optional.of(cancelled));
        when(orderRepository.findLockedByCheckoutGroupId("CHK-MIX")).thenReturn(List.of(cancelled, active));
        when(productRepository.findLockedByProductId("P-NEW")).thenReturn(Optional.of(stillReserved));
        when(orderRepository.saveAll(any(Iterable.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.cancelOrderForBuyer("ORD-MIX-1", buyer());

        assertEquals(3, alreadyRestored.getStock());
        assertEquals(4, stillReserved.getStock());
        assertEquals("CANCELLED", active.getStatus());
        verify(productRepository, never()).findLockedByProductId("P-OLD");
        verify(productRepository).findLockedByProductId("P-NEW");
    }

    @Test
    void rejectsStaleQuoteBeforeSnapshotAndPayment() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        when(orderFinancialSnapshotService.buyerPlatformFee()).thenReturn(new BigDecimal("2.00"));
        var error = assertThrows(ApiException.class, () -> orderService.placeOrder(
                request("COD", List.of(new OrderItemRequest("P-1", 2, null))), buyer()));
        assertTrue(error.getMessage().contains("Platform fee changed"));
        verify(orderFinancialSnapshotService, never()).capture(any(), any());
        verify(sellerDirectPaymentService, never()).createForOrder(any(), any());
    }

    @Test
    void placesOrderPersistsLineItemsAndReservesStockExactlyOnce() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = orderService.placeOrder(request("COD", List.of(new OrderItemRequest("P-1", 2, null))), buyer());

        assertEquals("PLACED", result.order().status());
        assertEquals("authenticated@example.test", result.order().buyerEmail());
        assertEquals("Authenticated Buyer", result.order().buyerName());
        assertEquals("PENDING_COD", result.order().paymentStatus());
        assertNotNull(result.order().orderId());
        assertEquals("", result.deliveryOtp(), "delivery OTP must be withheld from checkout placement response");
        assertEquals(3, product.getStock());
        assertEquals(1, result.order().items().size());
        assertEquals(2, result.order().items().get(0).quantity());
        assertEquals(new BigDecimal("40.00"), result.order().subtotal());
        verify(orderRepository, times(3)).saveAndFlush(any(OrderEntity.class));
        verify(orderFinancialSnapshotService).capture(any(OrderEntity.class), eq(BigDecimal.ZERO));
    }

    @Test
    void rejectsInsufficientStockWithoutPersistingOrder() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(1).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("COD", List.of(new OrderItemRequest("P-1", 2, null))), buyer()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals(1, product.getStock());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsUnsupportedPaymentMethodBeforeCatalogAccess() {
        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("CARD", List.of(new OrderItemRequest("P-1", 1, null))), buyer()));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(productRepository, never()).findLockedByProductId(anyString());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsClientSuppliedNegotiatedPriceWithoutAcceptedServerOffer() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("COD", List.of(
                        new OrderItemRequest("P-1", 1, BigDecimal.valueOf(1), null))), buyer()));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void appliesServerAcceptedOfferToOrderItemWithoutChangingCataloguePrice() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(new BigDecimal("20.00"))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.query(
                contains("SELECT m.OFFER_PRICE"),
                ArgumentMatchers.<ResultSetExtractor<BigDecimal>>any(),
                any(Object[].class)
        )).thenReturn(new BigDecimal("15.00"));

        var result = orderService.placeOrder(request("COD", List.of(
                new OrderItemRequest("P-1", 1, new BigDecimal("15.00"), "msg-accepted")
        )), buyer());

        assertEquals(new BigDecimal("15.00"), result.order().subtotal());
        assertEquals(new BigDecimal("15.00"), result.order().items().get(0).unitPrice());
        assertEquals(new BigDecimal("20.00"), product.getSellerPrice());
        assertEquals(4, product.getStock());
        verify(orderRepository, times(3)).saveAndFlush(any(OrderEntity.class));
    }

    @Test
    void rejectsMissingProductWithoutPersistingOrder() {
        when(productRepository.findLockedByProductId("missing")).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("COD", List.of(new OrderItemRequest("missing", 1, null))), buyer()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void buyerCanConfirmReadyStorePickupWithOwnOtp() {
        OrderEntity order = OrderEntity.builder()
                .orderId("PICKUP-ORDER-1")
                .buyerEmail("authenticated@example.test")
                .fulfilmentMode("STORE_PICKUP")
                .status("READY_FOR_PICKUP")
                .paymentMethod("COD")
                .paymentStatus("PENDING_COD")
                .deliveryOtp("0042")
                .build();
        when(orderRepository.findLockedByOrderId("PICKUP-ORDER-1")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = orderService.confirmStorePickup("PICKUP-ORDER-1", "0042", buyer());

        assertEquals("DELIVERED", order.getStatus());
        assertEquals("PICKED_UP_BY_BUYER", order.getFulfilmentStatus());
        assertEquals("PAID", order.getPaymentStatus());
        assertEquals("STORE_PICKUP", response.fulfilmentMode());
        verify(orderRepository).save(order);
    }

    @Test
    void buyerCannotConfirmStorePickupForAnotherBuyer() {
        OrderEntity order = OrderEntity.builder()
                .orderId("PICKUP-ORDER-2")
                .buyerEmail("owner@example.test")
                .fulfilmentMode("STORE_PICKUP")
                .status("READY_FOR_PICKUP")
                .deliveryOtp("0042")
                .build();
        when(orderRepository.findLockedByOrderId("PICKUP-ORDER-2")).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.confirmStorePickup("PICKUP-ORDER-2", "0042", buyer()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void allowsBuyerToTrackOnlyTheirOwnOrder() {
        OrderEntity order = OrderEntity.builder()
                .orderId("ORDER-1")
                .buyerEmail("authenticated@example.test")
                .build();
        when(orderRepository.findById("ORDER-1")).thenReturn(Optional.of(order));

        var result = orderService.trackForBuyer("ORDER-1", buyer());

        assertEquals("ORDER-1", result.orderId());
    }

    @Test
    void hidesAnotherBuyersOrderFromTheRequester() {
        OrderEntity order = OrderEntity.builder()
                .orderId("ORDER-1")
                .buyerEmail("owner@example.test")
                .build();
        when(orderRepository.findById("ORDER-1")).thenReturn(Optional.of(order));
        UserEntity otherBuyer = UserEntity.builder()
                .userId("USER-2").email("other@example.test").role("BUYER").build();

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.trackForBuyer("ORDER-1", otherBuyer));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }

    @Test
    void multiProfileAccountCanTrackOwnOrderWhenPrimaryRoleIsNotBuyer() {
        OrderEntity order = OrderEntity.builder()
                .orderId("ORDER-1")
                .buyerEmail("authenticated@example.test")
                .build();
        when(orderRepository.findById("ORDER-1")).thenReturn(Optional.of(order));
        UserEntity adminPrimary = UserEntity.builder()
                .userId("USER-1").email("authenticated@example.test").role("ADMIN").build();

        var result = orderService.trackForBuyer("ORDER-1", adminPrimary);

        assertEquals("ORDER-1", result.orderId());
    }

    @Test
    void aggregatesDuplicateCartLinesBeforeCheckingAvailableStock() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(3).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("COD", List.of(
                        new OrderItemRequest("P-1", 2, null),
                        new OrderItemRequest("P-1", 2, null))), buyer()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals(3, product.getStock());
        verify(productRepository, times(1)).findLockedByProductId("P-1");
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void aggregatesDuplicateCartLinesIntoOneReservedOrderItem() {
        SellerEntity seller = seller();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(seller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = orderService.placeOrder(request("COD", List.of(
                new OrderItemRequest("P-1", 2, null),
                new OrderItemRequest("P-1", 1, null))), buyer());

        assertEquals(2, product.getStock());
        assertEquals(1, result.order().items().size());
        assertEquals(3, result.order().items().get(0).quantity());
        assertEquals(new BigDecimal("60.00"), result.order().subtotal());
        verify(productRepository, times(1)).findLockedByProductId("P-1");
        verify(orderRepository, times(3)).saveAndFlush(any(OrderEntity.class));
    }


    @Test
    void nullMultiSellerCheckoutRequestReturnsBadRequestBeforeDatabaseAccess() {
        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(null, buyer(), null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, jdbc, googleRoutesService);
    }

    @Test
    void multiSellerCheckoutRejectsOnlinePaymentBeforeCatalogAccess() {
        MultiSellerCheckoutRequest request = multiSellerRequest("CARD", "DELIVERY",
                List.of(new OrderItemRequest("P-1", 1, null)));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(request, buyer(), null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, jdbc, googleRoutesService);
    }

    @Test
    void multiSellerCheckoutRejectsUnsupportedFulfilmentModeBeforeDatabaseAccess() {
        MultiSellerCheckoutRequest request = multiSellerRequest("COD", "COURIER",
                List.of(new OrderItemRequest("P-1", 1, null)));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(request, buyer(), null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, googleRoutesService);
    }

    @Test
    void multiSellerCheckoutRejectsEmptyCartBeforeCatalogAccess() {
        MultiSellerCheckoutRequest request = multiSellerRequest("COD", "DELIVERY", List.of());

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(request, buyer(), null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, googleRoutesService);
    }

    @Test
    void multiSellerCheckoutRejectsDisabledStorePickupBeforeCatalogAccess() {
        MultiSellerCheckoutRequest request = multiSellerRequest("COD", "STORE_PICKUP",
                List.of(new OrderItemRequest("P-1", 1, null)));
        when(deliveryConfigurationService.isStorePickupEnabled()).thenReturn(false);

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(request, buyer(), null));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verifyNoInteractions(orderRepository, sellerRepository, productRepository, googleRoutesService);
        verify(deliveryConfigurationService, never()).maxSellersPerBatch();
    }

    @Test
    void multiSellerCheckoutEnforcesConfiguredSellerLimitBeforeCreatingOrders() {
        List<SellerEntity> sellers = List.of(
                sellerWithId("SELLER-A"), sellerWithId("SELLER-B"),
                sellerWithId("SELLER-C"), sellerWithId("SELLER-D"));
        for (int i = 0; i < sellers.size(); i++) {
            ProductEntity product = ProductEntity.builder()
                    .productId("P-" + i).seller(sellers.get(i)).stock(10)
                    .sellerPrice(BigDecimal.TEN).additionalDiscountPercent(BigDecimal.ZERO).build();
            when(productRepository.findById("P-" + i)).thenReturn(Optional.of(product));
        }
        when(deliveryConfigurationService.maxSellersPerBatch()).thenReturn(3);
        when(jdbc.queryForList(contains("SELECT COMPLAINT_SUSPENDED FROM SELLERS"), any(Object[].class)))
                .thenReturn(List.of(Map.of("COMPLAINT_SUSPENDED", 0)));
        List<OrderItemRequest> items = List.of(
                new OrderItemRequest("P-0", 1, null),
                new OrderItemRequest("P-1", 1, null),
                new OrderItemRequest("P-2", 1, null),
                new OrderItemRequest("P-3", 1, null));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(multiSellerRequest("COD", "DELIVERY", items), buyer(), null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(productRepository, times(4)).findById(anyString());
        verify(orderRepository, never()).saveAndFlush(any(OrderEntity.class));
        verify(orderRepository, never()).saveAll(any(Iterable.class));
        verify(productRepository, never()).findLockedByProductId(anyString());
    }

    @Test
    void sharedDeliveryOtpIsAppliedToEverySellerChildOrder() {
        OrderEntity first = OrderEntity.builder().orderId("ORD-SHARED-1").deliveryOtp("1111").build();
        OrderEntity second = OrderEntity.builder().orderId("ORD-SHARED-2").deliveryOtp("2222").build();

        OrderService.applySharedDeliveryOtp(List.of(first, second), "4821");

        assertEquals("4821", first.getDeliveryOtp());
        assertEquals("4821", second.getDeliveryOtp());
    }

    @Test
    void mixedOwnerPickupGroupCannotReplay() throws Exception {
        var request = new MultiSellerCheckoutRequest("Fixture", "Kurali", "COD", "STORE_PICKUP",
                null, null, null, null, List.of(new OrderItemRequest("P-1",1,null)), null, null);
        String hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(String.valueOf(request).getBytes(StandardCharsets.UTF_8)));
        when(jdbc.queryForMap(contains("SELECT REQUEST_HASH,ORDER_ID"), any(Object[].class)))
                .thenReturn(Map.of("REQUEST_HASH", hash, "CHECKOUT_GROUP_ID", "group"));
        when(orderRepository.findLockedByCheckoutGroupId("group")).thenReturn(List.of(
                OrderEntity.builder().buyerUserId("USER-1").fulfilmentMode("STORE_PICKUP").build(),
                OrderEntity.builder().buyerUserId("USER-2").fulfilmentMode("STORE_PICKUP").build()));
        var failure = assertThrows(ApiException.class,
                () -> orderService.placeMultiSellerOrder(request, buyer(), null, "checkout-key-mixed"));
        assertEquals(HttpStatus.CONFLICT, failure.getStatus());
        verify(orderRepository).findLockedByCheckoutGroupId("group");
        verifyNoInteractions(productRepository, sellerRepository, orderFinancialSnapshotService);
    }

    @Test
    void matchingCheckoutIdempotencyKeyReplaysExistingOrderWithoutReservingStockAgain() throws Exception {
        PlaceOrderRequest checkoutRequest = request("COD", List.of(new OrderItemRequest("P-1", 1, null)));
        String hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(String.valueOf(checkoutRequest).getBytes(StandardCharsets.UTF_8)));
        when(jdbc.queryForMap(contains("SELECT REQUEST_HASH,ORDER_ID"), any(Object[].class)))
                .thenReturn(Map.of("REQUEST_HASH", hash, "ORDER_ID", "ORD-REPLAY", "CHECKOUT_GROUP_ID", ""));
        OrderEntity existing = OrderEntity.builder().orderId("ORD-REPLAY").buyerUserId("USER-1")
                .buyerEmail("authenticated@example.test").status("PLACED").items(new java.util.ArrayList<>()).build();
        when(orderRepository.findLockedByOrderId("ORD-REPLAY")).thenReturn(Optional.of(existing));

        var result = orderService.placeOrder(checkoutRequest, buyer(), null, "checkout-key-0001");

        assertEquals("ORD-REPLAY", result.order().orderId());
        verify(orderRepository).findLockedByOrderId("ORD-REPLAY");
        verifyNoInteractions(productRepository, sellerRepository, orderFinancialSnapshotService);
    }

    @Test
    void checkoutIdempotencyKeyCannotBeReusedForDifferentPayload() throws Exception {
        PlaceOrderRequest checkoutRequest = request("COD", List.of(new OrderItemRequest("P-1", 1, null)));
        when(jdbc.queryForMap(contains("SELECT REQUEST_HASH,ORDER_ID"), any(Object[].class)))
                .thenReturn(Map.of("REQUEST_HASH", "different-request-hash", "ORDER_ID", "ORD-OTHER", "CHECKOUT_GROUP_ID", ""));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(checkoutRequest, buyer(), null, "checkout-key-0002"));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verifyNoInteractions(productRepository, sellerRepository, orderRepository);
    }

    @Test
    void rejectsDeliveryWhenSellerLocationIsNotVerified() {
        SellerEntity unverifiedSeller = SellerEntity.builder().sellerId("SELLER-1")
                .storeName("Synthetic Store").status("APPROVED").codEnabled(true)
                .locationVerified(false).build();
        ProductEntity product = ProductEntity.builder().productId("P-1").seller(unverifiedSeller)
                .title("Synthetic Test Product").sellerPrice(BigDecimal.valueOf(20))
                .additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(unverifiedSeller));

        ApiException error = assertThrows(ApiException.class,
                () -> orderService.placeOrder(request("COD", List.of(new OrderItemRequest("P-1", 1, null))), buyer()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(orderRepository, never()).saveAndFlush(any(OrderEntity.class));
    }

    @Test
    void standaloneQuoteAndPlacementUseServerTariffAndRejectChangedDistance() {
        var seller = seller();
        var product = ProductEntity.builder().productId("P-1").seller(seller).title("Fixture")
                .sellerPrice(BigDecimal.valueOf(20)).additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
        when(productRepository.findById("P-1")).thenReturn(Optional.of(product));
        when(productRepository.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(call -> call.getArgument(0));
        when(deliveryConfigurationService.maxSellersPerBatch()).thenReturn(2);
        when(deliveryConfigurationService.customerBaseFee()).thenReturn(BigDecimal.valueOf(20));
        when(deliveryConfigurationService.customerPerKmFee()).thenReturn(BigDecimal.valueOf(2));
        when(googleRoutesService.calculateCombinedRouteKm(anyList())).thenReturn(new BigDecimal("2.50"));
        var items = List.of(new OrderItemRequest("P-1",1,null));
        var quotes = new CheckoutQuoteService(productRepository,orderService,deliveryConfigurationService,googleRoutesService,jdbc);
        var input = new com.kuraliupdates.bazaar.dto.order.CheckoutQuote.Request(items,"DELIVERY",30.0,76.5);
        for (int threshold : new int[]{499,20}) {
            seller.setMinOrderForFreeDelivery(BigDecimal.valueOf(threshold));
            var quote = quotes.preview(input,buyer());
            assertEquals(threshold == 20 ? 0 : 25, quote.deliveryFee().intValueExact());
            var request = new PlaceOrderRequest("Fixture","9876543210","buyer@example.test","Address","Kurali",
                    "SELLER-1",quote.subtotal(),BigDecimal.ZERO,quote.deliveryFee(),quote.totalAmount(),
                    "COD",BigDecimal.valueOf(99),30.0,76.5,"fixture",items,BigDecimal.ZERO,quote);
            var placed = orderService.placeOrder(request,buyer()).order();
            assertEquals(0,quote.totalAmount().compareTo(placed.totalAmount()));
            assertEquals(0,quote.deliveryFee().compareTo(placed.deliveryFee()));
            if (threshold == 499) {
                when(googleRoutesService.calculateCombinedRouteKm(anyList())).thenReturn(BigDecimal.TEN);
                assertEquals(HttpStatus.CONFLICT,assertThrows(ApiException.class,
                        () -> orderService.placeOrder(request,buyer())).getStatus());
            }
        }
    }

    @Test
    void groupedDeliveryAndPickupMatchReviewedSellerAmounts() {
        when(jdbc.queryForList(contains("SELECT COMPLAINT_SUSPENDED"),anyString()))
                .thenReturn(List.of(java.util.Map.of("COMPLAINT_SUSPENDED",0)));
        var saved = new java.util.HashMap<String,OrderEntity>();
        when(orderRepository.saveAndFlush(any(OrderEntity.class))).thenAnswer(call -> {
            OrderEntity row = call.getArgument(0);
            saved.put(row.getOrderId(), row);
            return row;
        });
        when(orderRepository.findById(anyString())).thenAnswer(call -> Optional.ofNullable(saved.get(call.getArgument(0))));
        for (String id : List.of("a","b")) {
            var seller = sellerWithId(id);
            if ("a".equals(id)) seller.setMinOrderForFreeDelivery(BigDecimal.valueOf(100));
            var product = ProductEntity.builder().productId(id).seller(seller).title("Fixture")
                    .sellerPrice(BigDecimal.valueOf(50)).additionalDiscountPercent(BigDecimal.ZERO).stock(5).build();
            when(productRepository.findById(id)).thenReturn(Optional.of(product));
            when(productRepository.findLockedByProductId(id)).thenReturn(Optional.of(product));
            when(sellerRepository.findById(id)).thenReturn(Optional.of(seller));
        }
        when(deliveryConfigurationService.maxSellersPerBatch()).thenReturn(2);
        when(deliveryConfigurationService.isStorePickupEnabled()).thenReturn(true);
        when(deliveryConfigurationService.customerBaseFee()).thenReturn(BigDecimal.valueOf(20));
        when(deliveryConfigurationService.customerPerKmFee()).thenReturn(BigDecimal.valueOf(2));
        when(googleRoutesService.calculateCombinedRouteKm(anyList())).thenReturn(new BigDecimal("2.50"));
        var items = List.of(new OrderItemRequest("b",1,null),new OrderItemRequest("a",2,null));
        var quotes = new CheckoutQuoteService(productRepository,orderService,deliveryConfigurationService,googleRoutesService,jdbc);
        for (String mode : List.of("DELIVERY","STORE_PICKUP")) {
            var input = new com.kuraliupdates.bazaar.dto.order.CheckoutQuote.Request(items,mode,30.0,76.5);
            var quote = quotes.preview(input,buyer());
            var request = new MultiSellerCheckoutRequest("Address","Kurali","COD",mode,null,30.0,76.5,
                    "fixture",items,BigDecimal.ZERO,quote);
            var placed = orderService.placeMultiSellerOrder(request,buyer(),null);
            assertEquals(2,placed.orders().size());
            assertEquals(0,new BigDecimal("DELIVERY".equals(mode) ? "158.33" : "150.00").compareTo(quote.totalAmount()));
            quote.verify(placed.orders());
        }
        verify(googleRoutesService,times(2)).calculateCombinedRouteKm(anyList());
    }

    private SellerEntity sellerWithId(String id) {
        return SellerEntity.builder().sellerId(id).storeName("Synthetic " + id)
                .status("APPROVED").storeOpen(true).codEnabled(true).locationVerified(true)
                .latitude(new BigDecimal("30.0000000")).longitude(new BigDecimal("76.5000000"))
                .minOrderForFreeDelivery(BigDecimal.valueOf(499))
                .baseDeliveryFee(BigDecimal.valueOf(35)).build();
    }

    private MultiSellerCheckoutRequest multiSellerRequest(String paymentMethod, String fulfilmentMode,
                                                           List<OrderItemRequest> items) {
        return new MultiSellerCheckoutRequest("Synthetic Test Address", "Kurali", paymentMethod,
                fulfilmentMode, BigDecimal.ZERO, 30.0, 76.5, "synthetic-place", items, BigDecimal.ZERO, null);
    }

    private UserEntity buyer() {
        return UserEntity.builder().userId("USER-1").name("Authenticated Buyer")
                .email("authenticated@example.test").phone("9876543210").role("ADMIN").build();
    }

    private SellerEntity seller() {
        return SellerEntity.builder().sellerId("SELLER-1").storeName("Synthetic Store")
                .status("APPROVED").codEnabled(true).locationVerified(true)
                .latitude(new BigDecimal("30.0000000")).longitude(new BigDecimal("76.5000000"))
                .minOrderForFreeDelivery(BigDecimal.valueOf(499))
                .baseDeliveryFee(BigDecimal.valueOf(35)).build();
    }

    private PlaceOrderRequest request(String paymentMethod, List<OrderItemRequest> items) {
        return new PlaceOrderRequest("Synthetic Buyer", "9876543210", "buyer@example.test",
                "Synthetic Test Address", "Kurali", "SELLER-1", BigDecimal.valueOf(200),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.valueOf(200),
                paymentMethod, null, 30.0, 76.5, "synthetic-place", items, BigDecimal.ZERO, null);
    }
}