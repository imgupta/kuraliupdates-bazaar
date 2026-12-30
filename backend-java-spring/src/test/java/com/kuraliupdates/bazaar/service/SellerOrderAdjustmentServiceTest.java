package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.dao.EmptyResultDataAccessException;

import java.math.BigDecimal;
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
    @Mock SellerCommercialLedgerService sellerCommercialLedgerService;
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
    void replaysSameSellerIdempotencyKeyWithoutCreatingAnotherBatch() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        when(jdbc.queryForMap(contains("FROM ORDERS WHERE"), eq("order-1"), eq("seller-1")))
                .thenReturn(Map.of("SELLER_ID","seller-1"));
        when(jdbc.queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForList(contains("IDEMPOTENCY_KEY"), any(Object[].class)))
                .thenReturn(List.<Map<String,Object>>of(Map.of("BATCH_ID", "batch-1", "ORDER_ID", "order-1")));
        Map<String,Object> existing = new HashMap<>();
        existing.put("batchId", "batch-1");
        existing.put("orderId", "order-1");
        existing.put("status", "NO_REFUND_REQUIRED");
        existing.put("updatedAt", java.sql.Timestamp.valueOf("2026-11-29 12:00:00"));
        when(jdbc.queryForMap(contains("WHERE BATCH_ID=? AND SELLER_ID=?"), any(Object[].class))).thenReturn(existing);
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_ITEMS"), any(Object[].class))).thenReturn(List.of());

        Map<String,Object> result = service.create("token", "order-1",
                List.of(Map.of("itemId", "item-1", "unavailableQuantity", 1)), "out of stock", "idem-1");

        var locks = org.mockito.Mockito.inOrder(jdbc);
        locks.verify(jdbc).queryForMap(contains("AND SELLER_ID=? FOR UPDATE"), eq("order-1"), eq("seller-1"));
        locks.verify(jdbc).queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"), eq("seller-1"));
        assertEquals("batch-1", result.get("batchId"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void buyerAdjustmentCasesRequireOwnedOrderAndReturnOnlyOwnedBatchItems() {
        UserEntity buyer = UserEntity.builder().userId("buyer-1").build();
        Map<String,Object> batch = new java.util.HashMap<>();
        batch.put("batchId", "batch-1");
        batch.put("orderId", "order-1");
        when(jdbc.queryForList(contains("SELECT ORDER_ID FROM ORDERS"), any(Object[].class)))
                .thenReturn(List.of(Map.of("ORDER_ID", "order-1")));
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=? AND BUYER_USER_ID=?"),
                any(Object[].class))).thenReturn(List.of(batch));
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_ITEMS"), any(Object[].class)))
                .thenReturn(List.of(Map.of("itemId", "item-1")));

        var result = service.buyerCases("order-1", buyer);

        assertEquals(1, result.size());
        assertEquals("batch-1", result.get(0).get("batchId"));
        assertEquals(1, ((List<?>) result.get(0).get("items")).size());
    }

    @Test
    void buyerAdjustmentCasesHideOrdersOwnedByAnotherAccount() {
        UserEntity buyer = UserEntity.builder().userId("buyer-1").build();
        when(jdbc.queryForList(contains("SELECT ORDER_ID FROM ORDERS"), any(Object[].class)))
                .thenReturn(List.of());

        ApiException error = assertThrows(ApiException.class, () -> service.buyerCases("other-order", buyer));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_BATCHES"), any(Object[].class));
    }

    @Test
    void rejectsRefundDestinationSubmissionForAnotherBuyersBatch() {
        when(jdbc.queryForMap(contains("BUYER_USER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));
        assertThrows(ApiException.class, () -> service.submitDestination("batch-1",
                com.kuraliupdates.bazaar.entity.UserEntity.builder().userId("buyer-other").build(),
                Map.of("type", "UPI", "upiId", "synthetic@bank")));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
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
    void completedUnavailableItemRefundCreatesLinkedCommissionReversal() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        Map<String,Object> batch = new HashMap<>();
        batch.put("STATUS", "REFUND_PENDING");
        batch.put("ORDER_ID", "order-1");
        batch.put("SELLER_ID", "seller-1");
        batch.put("ITEM_VALUE_REMOVED", new java.math.BigDecimal("80.00"));
        batch.put("REFUND_AMOUNT", new java.math.BigDecimal("90.00"));
        batch.put("DELIVERY_FEE_REFUND", new BigDecimal("8.00"));
        batch.put("BUYER_PLATFORM_FEE_REFUND", new BigDecimal("2.00"));
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES"), any(Object[].class)))
                .thenReturn(batch);
        when(jdbc.queryForObject(contains("COUNT(*)"), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbc.queryForMap(contains("SELECT BUYER_EMAIL"), any(Object[].class)))
                .thenReturn(Map.of("BUYER_EMAIL", "buyer@example.test", "BUYER_PHONE", "9999999999"));
        Map<String,Object> sellerView = new HashMap<>();
        sellerView.put("batchId", "batch-1");
        sellerView.put("status", "REFUND_REPORTED");
        sellerView.put("destinationCiphertext", null);
        sellerView.put("updatedAt", java.sql.Timestamp.valueOf("2026-11-29 12:00:00"));
        when(jdbc.queryForMap(contains("SELECT BATCH_ID AS"), any(Object[].class))).thenReturn(sellerView);
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_ITEMS"), any(Object[].class)))
                .thenReturn(List.of());

        service.completeRefund("token", "batch-1", "REFUND-123456");

        verify(sellerCommercialLedgerService).reverseBuyerFee("order-1", "seller-1", new BigDecimal("2.00"));
        verify(sellerCommercialLedgerService).reverseCommission(argThat(row ->
                "order-1".equals(row.get("ORDER_ID"))
                && "seller-1".equals(row.get("SELLER_ID"))
                && new java.math.BigDecimal("80.00").equals(row.get("RETURN_AMOUNT"))), eq("batch-1"));
    }

    @Test
    void doesNotAllowRetryUnlessSellerConfirmsNoTransferCompleted() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        assertThrows(ApiException.class, () -> service.refundFailed("token", "batch-1", false, "bank failed"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void partialAdjustmentRetainsFeesAndFinalCancellationSeparatesDeliveryAndBuyerFee() {
        when(sellerService.getCurrentSeller("token")).thenReturn(seller("APPROVED"));
        when(jdbc.queryForList(startsWith("SELECT SELLER_ID FROM SELLERS"),eq("seller-1")))
                .thenReturn(List.of(Map.of("SELLER_ID","seller-1")));
        when(jdbc.queryForList(contains("IDEMPOTENCY_KEY"),eq("seller-1"),anyString())).thenReturn(List.of());
        when(jdbc.queryForObject(startsWith("SELECT COUNT(*)"),eq(Integer.class),eq("order-1"))).thenReturn(0);
        when(jdbc.queryForObject(contains("MIN(ORIGINAL_TOTAL_AMOUNT)"),eq(BigDecimal.class),eq("order-1")))
                .thenReturn(null,new BigDecimal("90.00"));
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_ADJUSTMENT_ITEMS A JOIN"),anyString()))
                .thenReturn(List.of());
        when(jdbc.queryForMap(contains("FROM ORDERS WHERE"), any(Object[].class))).thenReturn(Map.of(
                "SELLER_ID","seller-1", "BUYER_USER_ID","buyer-1", "STATUS","ACCEPTED_BY_SELLER",
                "PAYMENT_METHOD","UPI", "PAYMENT_STATUS","PAID", "SUBTOTAL",new BigDecimal("80.00"),
                "DELIVERY_FEE",new BigDecimal("8.00"), "TOTAL_AMOUNT",new BigDecimal("90.00")));
        when(jdbc.queryForList(contains("SELECT PAYMENT_STATUS,REFUND_STATUS"), any(Object[].class)))
                .thenReturn(List.of(Map.of("PAYMENT_STATUS","PAYMENT_CONFIRMED")));
        when(jdbc.queryForMap(contains("FROM ORDER_ITEMS WHERE"), any(Object[].class)))
                .thenReturn(Map.of("QUANTITY",2,"TOTAL_PRICE",new BigDecimal("80.00")));
        when(jdbc.queryForList(contains("SELECT ITEM_ID,QUANTITY FROM ORDER_ITEMS"),any(Object[].class)))
                .thenReturn(List.of(Map.of("ITEM_ID","i","QUANTITY",2)));
        when(jdbc.queryForObject(contains("SUM(UNAVAILABLE_QUANTITY)"),eq(Integer.class),any(Object[].class)))
                .thenReturn(0,0,1,1);
        when(jdbc.queryForObject(contains("SUM(ITEM_VALUE_REMOVED"),eq(BigDecimal.class),any(Object[].class)))
                .thenReturn(BigDecimal.ZERO,new BigDecimal("40.00"));
        when(jdbc.queryForList(contains("SELECT BUYER_PLATFORM_FEE"),eq(BigDecimal.class),eq("order-1")))
                .thenReturn(List.of(new BigDecimal("2.00")));
        when(jdbc.queryForMap(contains("SELECT BATCH_ID AS"),any(Object[].class))).thenAnswer(i -> new HashMap<String,Object>());
        for (String key : List.of("partial","final")) {
            service.create("token","order-1",List.of(Map.of("itemId","i","unavailableQuantity",1)),"Unavailable",key);
        }
        var args = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc,times(2)).update(contains("INSERT INTO SELLER_ORDER_ADJUSTMENT_BATCHES"),args.capture());
        var partial = args.getAllValues().getFirst();
        var last = args.getAllValues().getLast();
        assertEquals(BigDecimal.ZERO,partial[9]);
        assertEquals(BigDecimal.ZERO,partial[10]);
        assertEquals(new BigDecimal("40.00"),partial[11]);
        assertEquals(new BigDecimal("50.00"),partial[12]);
        assertEquals(new BigDecimal("40.00"),last[8]);
        assertEquals(new BigDecimal("8.00"),last[9]);
        assertEquals(new BigDecimal("2.00"),last[10]);
        assertEquals(new BigDecimal("50.00"),last[11]);
        assertEquals(new BigDecimal("0.00"),last[12]);
    }
}
