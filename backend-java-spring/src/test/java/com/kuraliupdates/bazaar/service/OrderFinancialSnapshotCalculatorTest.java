package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderFinancialSnapshotCalculatorTest {
    @Test
    void calculatesDeterministicUnconfiguredTaxSnapshotAndComponents() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Rice").hsnCode("1006").taxCategoryCode("GROCERY").taxPriceMode("INCLUSIVE").build();
        OrderItemEntity item = OrderItemEntity.builder().itemId("I-1").product(product)
                .quantity(2).unitPrice(new BigDecimal("50.00")).totalPrice(new BigDecimal("100.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("O-1").subtotal(new BigDecimal("100.00"))
                .billDiscountAmount(new BigDecimal("5.00")).couponDiscountAmount(new BigDecimal("0.00"))
                .deliveryFee(new BigDecimal("20.00")).totalAmount(new BigDecimal("115.00"))
                .items(List.of(item)).build();

        var snapshot = OrderFinancialSnapshotCalculator.calculate(order);

        assertEquals(new BigDecimal("100.00"), snapshot.productSubtotal());
        assertEquals(new BigDecimal("5.00"), snapshot.billDiscount());
        assertEquals(new BigDecimal("20.00"), snapshot.buyerDeliveryFee());
        assertEquals(new BigDecimal("0.00"), snapshot.productTax());
        assertEquals(new BigDecimal("0.00"), snapshot.buyerServiceTax());
        assertEquals(new BigDecimal("115.00"), snapshot.orderTotal());
        assertEquals("UNCONFIGURED", snapshot.taxStatus());
        assertEquals("1006", snapshot.components().get(0).hsnCode());
        assertEquals("GROCERY", snapshot.components().get(0).taxCategoryCode());
        assertEquals("INCLUSIVE", snapshot.components().get(0).taxPriceMode());
        assertEquals(List.of("ITEM:I-1", "BILL_DISCOUNT", "BUYER_DELIVERY_FEE", "ORDER_TOTAL"),
                snapshot.components().stream().map(OrderFinancialSnapshotCalculator.Component::key).toList());
    }

    @Test
    void recordsBuyerFeeOnceInTheOrderTotal() {
        var item = OrderItemEntity.builder().itemId("I-1").product(ProductEntity.builder().productId("P").title("Rice").build())
                .quantity(1).unitPrice(BigDecimal.TEN).totalPrice(BigDecimal.TEN).build();
        var order = OrderEntity.builder().orderId("O").subtotal(BigDecimal.TEN).deliveryFee(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("12.00")).items(List.of(item)).build();
        var snapshot = OrderFinancialSnapshotCalculator.calculate(order, new BigDecimal("2.00"));
        assertEquals(new BigDecimal("12.00"), snapshot.orderTotal());
        assertEquals(new BigDecimal("2.00"), snapshot.buyerPlatformFee());
        assertEquals(1, snapshot.components().stream().filter(c -> c.key().equals("BUYER_PLATFORM_FEE")).count());
    }

    @Test
    void rejectsNullAndNegativeBuyerPlatformFees() {
        OrderEntity order = OrderEntity.builder().orderId("O-INVALID-FEE").build();
        assertThrows(NullPointerException.class, () -> OrderFinancialSnapshotCalculator.calculate(order, null));
        assertThrows(IllegalArgumentException.class,
                () -> OrderFinancialSnapshotCalculator.calculate(order, new BigDecimal("-0.01")));
    }

    @Test
    void rejectsSnapshotWhenPersistedOrderTotalDoesNotReconcile() {
        OrderEntity order = OrderEntity.builder().orderId("O-2").subtotal(new BigDecimal("100.00"))
                .billDiscountAmount(new BigDecimal("5.00")).deliveryFee(new BigDecimal("20.00"))
                .totalAmount(new BigDecimal("120.00")).items(List.of()).build();

        assertThrows(IllegalStateException.class, () -> OrderFinancialSnapshotCalculator.calculate(order));
    }

    @Test
    void rejectsSnapshotWhenOrderLinesDoNotMatchSubtotal() {
        ProductEntity product = ProductEntity.builder().productId("P-2").title("Milk").build();
        OrderItemEntity item = OrderItemEntity.builder().itemId("I-2").product(product)
                .quantity(1).unitPrice(new BigDecimal("90.00")).totalPrice(new BigDecimal("90.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("O-3").subtotal(new BigDecimal("100.00"))
                .deliveryFee(new BigDecimal("0.00")).totalAmount(new BigDecimal("100.00"))
                .items(List.of(item)).build();

        assertThrows(IllegalStateException.class, () -> OrderFinancialSnapshotCalculator.calculate(order));
    }
}
