package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.dto.seller.SellerDiscountRequest;
import com.kuraliupdates.bazaar.entity.BillDiscountEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerService;
import com.kuraliupdates.bazaar.service.SellerOrderAdjustmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerControllerAuthorizationTest {
    private static final String AUTHORIZATION = "Bearer seller-session";

    @Mock private SellerRepository sellerRepository;
    @Mock private ProductRepository productRepository;
    @Mock private SellerService sellerService;
    @Mock private AuthService authService;
    @Mock private SellerOrderAdjustmentService orderAdjustmentService;
    @InjectMocks private SellerController controller;

    @Test
    void currentSellerUsesTheBearerSessionToken() {
        SellerEntity seller = mock(SellerEntity.class);
        when(sellerService.getCurrentSeller("seller-session")).thenReturn(seller);

        assertSame(seller, controller.getCurrentSeller(AUTHORIZATION).getBody());
        verify(sellerService).getCurrentSeller("seller-session");
    }

    @Test
    void availabilityMutationUsesTheBearerSessionToken() {
        SellerEntity seller = mock(SellerEntity.class);
        when(sellerService.updateStoreAvailability("seller-session", true)).thenReturn(seller);

        assertSame(seller, controller.updateStoreAvailability(AUTHORIZATION, java.util.Map.of("open", true)).getBody());
        verify(sellerService).updateStoreAvailability("seller-session", true);
    }

    @Test
    void productReadAndCreateUseTheBearerSessionToken() {
        when(sellerService.getProducts("seller-session")).thenReturn(List.of());
        when(sellerService.addProduct(eq("seller-session"), isNull())).thenReturn(mock(ProductResponse.class));

        assertTrue(controller.getMyProducts(AUTHORIZATION).getBody().isEmpty());
        assertNotNull(controller.addMyProduct(AUTHORIZATION, null).getBody());

        verify(sellerService).getProducts("seller-session");
        verify(sellerService).addProduct("seller-session", null);
    }

    @Test
    void productUpdateAndDeleteUseTheBearerSessionToken() {
        when(sellerService.updateProduct(eq("seller-session"), eq("PRODUCT-1"), isNull()))
                .thenReturn(mock(ProductResponse.class));

        assertNotNull(controller.updateMyProduct(AUTHORIZATION, "PRODUCT-1", null).getBody());
        controller.deleteMyProduct(AUTHORIZATION, "PRODUCT-1");

        verify(sellerService).updateProduct("seller-session", "PRODUCT-1", null);
        verify(sellerService).deleteProduct("seller-session", "PRODUCT-1");
    }

    @Test
    void orderReadAndStatusMutationUseTheBearerSessionToken() {
        OrderResponse order = mock(OrderResponse.class);
        when(sellerService.getOrders("seller-session")).thenReturn(List.of(order));
        when(sellerService.updateOrderStatus("seller-session", "ORDER-1", "ACCEPTED_BY_SELLER"))
                .thenReturn(order);

        assertEquals(List.of(order), controller.getMyOrders(AUTHORIZATION).getBody());
        assertSame(order, controller.updateMyOrderStatus(
                AUTHORIZATION, "ORDER-1", "ACCEPTED_BY_SELLER").getBody());

        verify(sellerService).getOrders("seller-session");
        verify(sellerService).updateOrderStatus("seller-session", "ORDER-1", "ACCEPTED_BY_SELLER");
    }

    @Test
    void discountReadCreateAndDeleteUseTheBearerSessionToken() {
        BillDiscountEntity discount = mock(BillDiscountEntity.class);
        when(sellerService.getDiscounts("seller-session")).thenReturn(List.of(discount));
        when(sellerService.addDiscount(eq("seller-session"), isNull())).thenReturn(discount);

        assertEquals(List.of(discount), controller.getMyDiscounts(AUTHORIZATION).getBody());
        assertSame(discount, controller.addMyDiscount(AUTHORIZATION, null).getBody());
        controller.deleteMyDiscount(AUTHORIZATION, "DISCOUNT-1");

        verify(sellerService).getDiscounts("seller-session");
        verify(sellerService).addDiscount("seller-session", null);
        verify(sellerService).deleteDiscount("seller-session", "DISCOUNT-1");
    }

    @Test
    void orderAdjustmentAndExternalRefundActionsUseTheSellerSessionToken() {
        List<java.util.Map<String,Object>> cases = List.of(java.util.Map.of("batchId", "batch-1"));
        java.util.Map<String,Object> items = java.util.Map.of("items",
                List.of(java.util.Map.of("itemId", "item-1", "quantity", 1)),
                "reason", "Out of stock");
        when(orderAdjustmentService.sellerCases("seller-session")).thenReturn(cases);
        when(orderAdjustmentService.create(eq("seller-session"), eq("ORDER-1"), anyList(),
                eq("Out of stock"), eq("idem-12345678"))).thenReturn(java.util.Map.of("batchId", "batch-1"));
        when(orderAdjustmentService.revealRefundDestination("seller-session", "batch-1"))
                .thenReturn(java.util.Map.of("destinationVersion", "v1"));
        when(orderAdjustmentService.startRefund("seller-session", "batch-1", "v1"))
                .thenReturn(java.util.Map.of("status", "REFUND_PENDING"));
        when(orderAdjustmentService.completeRefund("seller-session", "batch-1", "REF123456"))
                .thenReturn(java.util.Map.of("status", "REFUND_REPORTED"));
        when(orderAdjustmentService.refundFailed("seller-session", "batch-1", true, "No transfer"))
                .thenReturn(java.util.Map.of("status", "REFUND_FAILED"));

        assertEquals(cases, controller.getMyOrderAdjustments(AUTHORIZATION).getBody());
        assertEquals("batch-1", controller.markOrderItemsUnavailable(AUTHORIZATION, "ORDER-1",
                "idem-12345678", items).getBody().get("batchId"));
        assertEquals("v1", controller.revealOrderRefundDestination(AUTHORIZATION, "batch-1").getBody().get("destinationVersion"));
        assertEquals("REFUND_PENDING", controller.startExternalOrderRefund(AUTHORIZATION, "batch-1",
                java.util.Map.of("destinationVersion", "v1")).getBody().get("status"));
        assertEquals("REFUND_REPORTED", controller.completeExternalOrderRefund(AUTHORIZATION, "batch-1",
                java.util.Map.of("reference", "REF123456")).getBody().get("status"));
        assertEquals("REFUND_FAILED", controller.failExternalOrderRefund(AUTHORIZATION, "batch-1",
                java.util.Map.of("confirmsNoTransfer", true, "reason", "No transfer")).getBody().get("status"));

        verify(orderAdjustmentService).sellerCases("seller-session");
        verify(orderAdjustmentService).create(eq("seller-session"), eq("ORDER-1"), anyList(),
                eq("Out of stock"), eq("idem-12345678"));
        verify(orderAdjustmentService).revealRefundDestination("seller-session", "batch-1");
        verify(orderAdjustmentService).startRefund("seller-session", "batch-1", "v1");
        verify(orderAdjustmentService).completeRefund("seller-session", "batch-1", "REF123456");
        verify(orderAdjustmentService).refundFailed("seller-session", "batch-1", true, "No transfer");
    }

    @Test
    void unavailableItemMutationRejectsMalformedItemListsBeforeServiceAccess() {
        var response = controller.markOrderItemsUnavailable(AUTHORIZATION, "ORDER-1",
                "idem-12345678", java.util.Map.of("items", List.of("not-an-item")));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(orderAdjustmentService);
    }

    @Test
    void missingOrMalformedBearerHeaderIsRejectedByTheSessionBackedServiceBeforeMutation() {
        when(sellerService.updateStoreAvailability(null, true))
                .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "No active token"));
        when(sellerService.addProduct(isNull(), isNull()))
                .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "No active token"));

        assertThrows(ApiException.class,
                () -> controller.updateStoreAvailability(null, java.util.Map.of("open", true)));
        assertThrows(ApiException.class,
                () -> controller.addMyProduct("Basic not-a-bearer", null));

        verify(sellerService).updateStoreAvailability(null, true);
        verify(sellerService).addProduct(null, null);
        verifyNoMoreInteractions(sellerService);
    }

}
