package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPurchaseInvoiceInventoryServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerService sellerService;
    @InjectMocks private SellerPurchaseInvoiceInventoryService service;

    private static SellerEntity seller() {
        return SellerEntity.builder().sellerId("seller-1").category("Grocery").build();
    }

    private static Map<String, Object> line(BigDecimal quantity) {
        return Map.of("ITEM_ID", "item-1", "EXTRACTED_NAME", "Milk",
                "EXTRACTED_QUANTITY", quantity, "UNIT", "piece",
                "MRP", new BigDecimal("50.00"), "SELLER_PRICE", new BigDecimal("40.00"));
    }

    private static ProductResponse product() {
        return new ProductResponse("product-1", "seller-1", null, "Milk", "Grocery",
                null, null, new BigDecimal("50.00"), new BigDecimal("40.00"),
                BigDecimal.ZERO, new BigDecimal("40.00"), 5, "piece", List.of("purchase-invoice"), 0);
    }

    @Test
    void postingCreatesProductsLinksLinesAndCompletesOwnedDraft() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(contains("SELECT ITEM_ID,EXTRACTED_NAME"), any(Object[].class))).thenReturn(List.of(line(new BigDecimal("5"))));
        when(sellerService.addProduct(eq("seller-token"), any())).thenReturn(product());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.postToInventory("Bearer seller-token", seller(), "invoice-1");

        assertEquals("POSTED", result.get("status"));
        assertEquals(1, result.get("productsAdded"));
        verify(sellerService).addProduct(eq("seller-token"), argThat(request ->
                "Milk".equals(request.title()) && Integer.valueOf(5).equals(request.stock())
                        && new BigDecimal("50.00").equals(request.mrp())));
        verify(jdbc).update(contains("CREATED_PRODUCT_ID"), any(Object[].class));
        verify(jdbc).update(contains("INVOICE_STATUS='CONFIRMED'"), any(Object[].class));
    }

    @Test
    void fractionalStockQuantityIsRejectedBeforeProductCreation() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(contains("SELECT ITEM_ID,EXTRACTED_NAME"), any(Object[].class))).thenReturn(List.of(line(new BigDecimal("1.5"))));

        assertThrows(ApiException.class,
                () -> service.postToInventory("Bearer seller-token", seller(), "invoice-1"));

        verifyNoInteractions(sellerService);
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void missingBearerTokenOrNoConfirmedLinesCannotPostInventory() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(contains("SELECT ITEM_ID,EXTRACTED_NAME"), any(Object[].class))).thenReturn(List.of());

        assertThrows(ApiException.class,
                () -> service.postToInventory("Bearer seller-token", seller(), "invoice-1"));
        assertThrows(ApiException.class,
                () -> service.postToInventory(null, seller(), "invoice-1"));

        verifyNoInteractions(sellerService);
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void changedLineLinkPreventsInvoiceCompletion() {
        when(jdbc.queryForList(contains("STATUS FROM SELLERS"), eq(String.class), eq("seller-1"))).thenReturn(List.of("APPROVED"));
        when(jdbc.queryForList(contains("INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES"), eq(String.class), eq("invoice-1"), eq("seller-1"))).thenReturn(List.of("NEEDS_REVIEW"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(contains("SELECT ITEM_ID,EXTRACTED_NAME"), any(Object[].class))).thenReturn(List.of(line(new BigDecimal("5"))));
        when(sellerService.addProduct(eq("seller-token"), any())).thenReturn(product());
        when(jdbc.update(contains("CREATED_PRODUCT_ID"), any(Object[].class))).thenReturn(0);

        assertThrows(ApiException.class,
                () -> service.postToInventory("Bearer seller-token", seller(), "invoice-1"));

        verify(jdbc, never()).update(contains("INVOICE_STATUS='CONFIRMED'"), any(Object[].class));
    }
}
