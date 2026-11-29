package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.EmptyResultDataAccessException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerOrderAdjustmentServiceTest {
    @Mock JdbcTemplate jdbc;
    @Mock SellerService sellerService;
    @Mock RefundDestinationCrypto destinationCrypto;
    @InjectMocks SellerOrderAdjustmentService service;

    private SellerEntity seller(String status) {
        return SellerEntity.builder().sellerId("seller-1").userId("user-seller-1").status(status).build();
    }

    @Test
    void rejectsUnapprovedSellerBeforeDatabaseAccess() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("PENDING"));
        assertThrows(ApiException.class, () -> service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", "idem-1"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void requiresIdempotencyKeyBeforeDatabaseAccess() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        assertThrows(ApiException.class, () -> service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", " "));
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsUnavailableItemsBeforeSellerAcceptsOrder() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        when(jdbc.queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbc.queryForList(contains("IDEMPOTENCY_KEY"), any(Object[].class)))
                .thenReturn(List.of());
        Map<String,Object> order = new HashMap<>();
        order.put("SELLER_ID", "seller-1");
        order.put("BUYER_USER_ID", "buyer-1");
        order.put("STATUS", "PLACED");
        when(jdbc.queryForMap(contains("FROM ORDERS WHERE"), any(Object[].class))).thenReturn(order);

        assertThrows(ApiException.class, () -> service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", "idem-1"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void rejectsCrossSellerOrderWithoutReadingItemsOrCreatingAdjustment() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        when(jdbc.queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbc.queryForList(contains("IDEMPOTENCY_KEY"), any(Object[].class)))
                .thenReturn(List.of());
        Map<String,Object> order = new HashMap<>();
        order.put("SELLER_ID", "seller-2");
        order.put("BUYER_USER_ID", "buyer-1");
        order.put("STATUS", "ACCEPTED_BY_SELLER");
        when(jdbc.queryForMap(contains("FROM ORDERS WHERE"), any(Object[].class))).thenReturn(order);

        assertThrows(ApiException.class, () -> service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", "idem-1"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verify(jdbc, never()).queryForMap(contains("FROM ORDER_ITEMS"), any(Object[].class));
    }

    @Test
    void refusesToAdjustUpiOrderWhileBuyerReferenceAwaitsSellerVerification() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        when(jdbc.queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbc.queryForList(contains("IDEMPOTENCY_KEY"), any(Object[].class)))
                .thenReturn(List.of());
        Map<String,Object> order = new HashMap<>();
        order.put("SELLER_ID", "seller-1");
        order.put("BUYER_USER_ID", "buyer-1");
        order.put("STATUS", "ACCEPTED_BY_SELLER");
        order.put("PAYMENT_METHOD", "UPI");
        order.put("PAYMENT_STATUS", "PENDING");
        when(jdbc.queryForMap(contains("FROM ORDERS WHERE"), any(Object[].class))).thenReturn(order);
        when(jdbc.queryForList(contains("SELECT PAYMENT_STATUS,REFUND_STATUS"), any(Object[].class)))
                .thenReturn(List.<Map<String,Object>>of(Map.of("PAYMENT_STATUS", "AWAITING_SELLER_CONFIRMATION", "REFUND_STATUS", "NOT_REQUESTED")));

        assertThrows(ApiException.class, () -> service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", "idem-1"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void refusesRefundStartWhenBuyerChangedDestinationAfterSellerViewedIt() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        Map<String,Object> batch = new HashMap<>();
        batch.put("STATUS", "REFUND_READY");
        batch.put("DESTINATION_CIPHERTEXT", "encrypted-payload");
        batch.put("UPDATED_AT", java.sql.Timestamp.valueOf("2026-11-29 12:00:00"));
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES"), any(Object[].class))).thenReturn(batch);
        when(destinationCrypto.version("encrypted-payload", batch.get("UPDATED_AT"))).thenReturn("latest-version");

        assertThrows(ApiException.class, () -> service.startRefund("token", "batch-1", "stale-version"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void requiresActualRefundReferenceBeforeCompletingExternalTransfer() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        assertThrows(ApiException.class, () -> service.completeRefund("token", "batch-1", " "));
        verifyNoInteractions(jdbc);
    }

    @Test
    void doesNotAllowRetryUnlessSellerConfirmsNoTransferCompleted() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        assertThrows(ApiException.class, () -> service.refundFailed("token", "batch-1", false, "bank failed"));
        verifyNoInteractions(jdbc);
    }
}
