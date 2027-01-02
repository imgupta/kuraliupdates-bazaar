package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.service.SellerCommercialLedgerService;
import com.kuraliupdates.bazaar.service.AdminOrderRefundService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderRefundCommissionBasisTest {
    @Mock private OrderRepository orders;
    @Mock private ProductRepository products;
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerCommercialLedgerService ledger;
    private AdminOrderRefundService refundService;
    private AdminOrderController controller;

    @BeforeEach
    void setUp() {
        refundService = new AdminOrderRefundService(orders, jdbc, ledger);
        controller = new AdminOrderController(null, null, null, null, refundService);
    }

    private OrderEntity order() {
        SellerEntity seller=SellerEntity.builder().sellerId("seller-1").build();
        return OrderEntity.builder().orderId("order-1").seller(seller)
            .buyerName("Buyer").buyerPhone("9999999999").buyerEmail("buyer@example.test")
            .deliveryAddress("Address").deliveryLocality("Kurali")
            .paymentStatus("PAID").totalAmount(new BigDecimal("100.00"))
            .subtotal(new BigDecimal("90.00")).paymentMethod("UPI").status("DELIVERED").build();
    }
    private void adminContext() {
        UserEntity admin=UserEntity.builder().userId("admin-1").email("admin@example.test")
            .name("Admin").isAdmin(1).build();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(admin,null,List.of()));
    }
    private void stubOrderLock(boolean sellerReturnExists) {
        when(jdbc.queryForObject(anyString(),eq(String.class),any(Object[].class))).thenReturn("order-1");
        when(jdbc.queryForObject(anyString(),eq(Integer.class),any(Object[].class))).thenAnswer(invocation -> {
            String sql=invocation.getArgument(0);
            return sql.contains("SELLER_RETURN_CASES") && sellerReturnExists ? 1 : 0;
        });
    }
    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void refundRequestPersistsProductOnlyCommissionBasisSeparatelyFromTotalRefund() {
        adminContext();
        stubOrderLock(false);
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(BigDecimal.ZERO);
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        Map<String,Object> result=controller.requestRefund("order-1",Map.of(
            "amount","50.00","commissionRefundBasis","30.00","reason","Product refund"));

        assertEquals(new BigDecimal("30.00"),result.get("commissionRefundBasis"));
        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO ADMIN_ORDER_REFUNDS"),args.capture());
        assertEquals(new BigDecimal("50.00"),args.getValue()[2]);
        assertEquals(new BigDecimal("30.00"),args.getValue()[3]);
        verifyNoInteractions(ledger);
    }

    @Test
    void refundRequestDoesNotInferCommissionBasisWhenSnapshotHasNoConfiguredBasis() {
        adminContext();
        stubOrderLock(false);
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        Map<String,Object> snapshot=new java.util.HashMap<>();
        snapshot.put("COMMISSION_BASIS_AMOUNT",null);
        when(jdbc.queryForList(contains("COMMISSION_BASIS_AMOUNT"),any(Object[].class)))
            .thenReturn(List.of(snapshot));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.requestRefund("order-1",Map.of(
                "amount","50.00","commissionRefundBasis","10.00","reason","Unconfigured basis")));

        verify(jdbc,never()).update(contains("INSERT INTO ADMIN_ORDER_REFUNDS"),any(Object[].class));
    }

    @Test
    void refundRequestRequiresExplicitProductBasisEvenForDeliveryOnlyRefunds() {
        adminContext();
        stubOrderLock(false);
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.requestRefund("order-1",Map.of("amount","20.00","reason","Missing basis")));

        verify(jdbc,never()).update(contains("INSERT INTO ADMIN_ORDER_REFUNDS"),any(Object[].class));
    }

    @Test
    void adminRefundRequestRejectsExistingSellerReturnCase() {
        adminContext();
        stubOrderLock(true);
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.requestRefund("order-1",Map.of(
                "amount","50.00","commissionRefundBasis","30.00","reason","Duplicate path")));

        verify(jdbc,never()).update(contains("INSERT INTO ADMIN_ORDER_REFUNDS"),any(Object[].class));
    }

    @Test
    void refundRequestCannotReserveMoreThanRemainingOrderCommissionBasis() {
        adminContext();
        stubOrderLock(false);
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForList(contains("COMMISSION_BASIS_AMOUNT"),any(Object[].class)))
            .thenReturn(List.of(Map.of("COMMISSION_BASIS_AMOUNT",new BigDecimal("20.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(BigDecimal.ZERO);

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.requestRefund("order-1",Map.of(
                "amount","50.00","commissionRefundBasis","30.00","reason","Basis exceeds order value")));

        verify(jdbc,never()).update(contains("INSERT INTO ADMIN_ORDER_REFUNDS"),any(Object[].class));
    }

    @Test
    void processedAdminRefundAppendsCommissionReversalUsingStoredProductBasis() {
        adminContext();
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForMap(contains("COMMISSION_REFUND_BASIS"),any(Object[].class))).thenReturn(Map.of(
            "AMOUNT",new BigDecimal("50.00"),"COMMISSION_REFUND_BASIS",new BigDecimal("30.00")));
        stubProcessedTotal(new BigDecimal("50.00"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        Map<String,Object> result=controller.markRefundProcessed("order-1","refund-1",
            Map.of("transactionReference","provider-ref-1"));

        assertEquals("PROCESSED",result.get("status"));
        verify(ledger, never()).reverseFullBuyerFee(anyString(),anyString());
        verify(ledger).reverseCommission(argThat(refund ->
            "order-1".equals(refund.get("ORDER_ID"))
            && "seller-1".equals(refund.get("SELLER_ID"))
            && new BigDecimal("30.00").equals(refund.get("RETURN_AMOUNT"))),eq("refund-1"));
    }

    @Test
    void processedDeliveryOnlyRefundDoesNotReverseProductCommission() {
        adminContext();
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForMap(anyString(),any(Object[].class))).thenReturn(Map.of(
            "AMOUNT",new BigDecimal("10.00"),"COMMISSION_REFUND_BASIS",BigDecimal.ZERO));
        stubProcessedTotal(new BigDecimal("10.00"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        controller.markRefundProcessed("order-1","refund-delivery",
            Map.of("transactionReference","provider-ref-2"));

        verifyNoInteractions(ledger);
    }

    @Test
    void processedFullRefundReversesTheSnapshottedBuyerFee() {
        adminContext();
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForMap(contains("COMMISSION_REFUND_BASIS"),any(Object[].class))).thenReturn(Map.of(
            "AMOUNT",new BigDecimal("100.00"),"COMMISSION_REFUND_BASIS",new BigDecimal("90.00")));
        stubProcessedTotal(new BigDecimal("100.00"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);
        controller.markRefundProcessed("order-1","refund-full", Map.of("transactionReference","provider-ref-full"));
        verify(ledger).reverseFullBuyerFee("order-1", "seller-1");
        var sequence = inOrder(jdbc, ledger);
        sequence.verify(jdbc).queryForObject("SELECT ORDER_ID FROM ORDERS WHERE ORDER_ID=? FOR UPDATE", String.class, "order-1");
        sequence.verify(ledger).reverseFullBuyerFee("order-1", "seller-1");
        sequence.verify(ledger).reverseCommission(anyMap(), eq("refund-full"));
    }

    private void stubProcessedTotal(BigDecimal total) {
        when(jdbc.queryForObject("SELECT ORDER_ID FROM ORDERS WHERE ORDER_ID=? FOR UPDATE", String.class, "order-1")).thenReturn("order-1");
        when(jdbc.queryForObject(eq("SELECT SUM(AMOUNT) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS='PROCESSED'"),
                eq(BigDecimal.class), eq("order-1"))).thenReturn(total);
    }

    @Test
    void inconsistentProcessedTotalsBlockLedgerAndNotices() {
        adminContext();
        when(orders.findById("order-1")).thenReturn(Optional.of(order()));
        when(jdbc.queryForMap(anyString(),any(Object[].class))).thenReturn(Map.of(
                "AMOUNT", BigDecimal.TEN, "COMMISSION_REFUND_BASIS", BigDecimal.ONE));
        when(jdbc.update(startsWith("UPDATE ADMIN_ORDER_REFUNDS"),any(Object[].class))).thenReturn(1);
        for (BigDecimal total : new BigDecimal[]{null, new BigDecimal("100.01"), new BigDecimal("9.99")}) {
            stubProcessedTotal(total);
            var error = assertThrows(org.springframework.web.server.ResponseStatusException.class, () ->
                    controller.markRefundProcessed("order-1","refund-x", Map.of("transactionReference","ref-x")));
            assertEquals(409, error.getStatusCode().value());
            assertEquals("Refund totals require reconciliation.", error.getReason());
        }
        verifyNoInteractions(ledger);
        verify(jdbc, never()).update(startsWith("INSERT"),any(Object[].class));
    }
}
