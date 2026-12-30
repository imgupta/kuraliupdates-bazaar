package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure, deterministic calculator for order-time financial snapshot components.
 * Tax-bearing components intentionally remain unconfigured until approved rules exist.
 */
public final class OrderFinancialSnapshotCalculator {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private OrderFinancialSnapshotCalculator() { }

    public record Component(
            String key,
            String type,
            String sourceType,
            String sourceId,
            String productId,
            String hsnCode,
            String taxCategoryCode,
            String taxPriceMode,
            String description,
            BigDecimal quantity,
            BigDecimal unitAmount,
            BigDecimal basisAmount,
            BigDecimal amount,
            String taxStatus,
            int displayOrder) { }

    public record Snapshot(
            BigDecimal productSubtotal,
            BigDecimal billDiscount,
            BigDecimal couponDiscount,
            BigDecimal buyerDeliveryFee,
            BigDecimal buyerPlatformFee,
            BigDecimal productTax,
            BigDecimal buyerServiceTax,
            BigDecimal orderTotal,
            String taxStatus,
            List<Component> components) { }

    public static Snapshot calculate(OrderEntity order) {
        return calculate(order, ZERO);
    }

    public static Snapshot calculate(OrderEntity order, BigDecimal platformFee) {
        Objects.requireNonNull(order, "order is required");
        Objects.requireNonNull(platformFee, "platform fee is required");
        if (platformFee.signum() < 0) {
            throw new IllegalArgumentException("Buyer platform fee cannot be negative");
        }
        if (order.getSubtotal() == null || order.getTotalAmount() == null) {
            throw new IllegalStateException("Order subtotal and total are required for a financial snapshot");
        }
        BigDecimal subtotal = money(order.getSubtotal());
        BigDecimal billDiscount = money(order.getBillDiscountAmount());
        BigDecimal couponDiscount = money(order.getCouponDiscountAmount());
        BigDecimal deliveryFee = money(order.getDeliveryFee());
        BigDecimal total = money(order.getTotalAmount());

        if (subtotal.signum() < 0 || billDiscount.signum() < 0 || couponDiscount.signum() < 0
                || deliveryFee.signum() < 0 || total.signum() < 0) {
            throw new IllegalArgumentException("Order financial values cannot be negative");
        }

        BigDecimal expected = subtotal.subtract(billDiscount).subtract(couponDiscount)
                .add(deliveryFee).add(money(platformFee)).setScale(2, RoundingMode.HALF_UP);
        if (expected.compareTo(total) != 0) {
            throw new IllegalStateException("Order financial snapshot does not reconcile to the persisted order total");
        }

        List<Component> components = new ArrayList<>();
        int position = 10;
        List<OrderItemEntity> items = order.getItems() == null
                ? List.of() : order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getItemId() == null ? "" : item.getItemId()))
                .toList();
        if (items.isEmpty()) {
            throw new IllegalStateException("An order financial snapshot requires at least one product line");
        }
        BigDecimal lineTotal = ZERO;
        for (OrderItemEntity item : items) {
            if (item.getItemId() == null || item.getItemId().isBlank() || item.getProduct() == null
                    || item.getProduct().getProductId() == null || item.getQuantity() == null
                    || item.getQuantity() <= 0 || item.getUnitPrice() == null || item.getTotalPrice() == null) {
                throw new IllegalStateException("Order item financial data is incomplete");
            }
            BigDecimal amount = money(item.getTotalPrice());
            if (amount.signum() < 0) {
                throw new IllegalStateException("Order item financial amount cannot be negative");
            }
            lineTotal = lineTotal.add(amount);
            String productId = item.getProduct().getProductId();
            components.add(new Component(
                    "ITEM:" + item.getItemId(), "PRODUCT_LINE", "ORDER_ITEM", item.getItemId(),
                    productId, item.getProduct().getHsnCode(), item.getProduct().getTaxCategoryCode(),
                    item.getProduct().getTaxPriceMode() == null ? "UNCONFIGURED" : item.getProduct().getTaxPriceMode(),
                    item.getProduct().getTitle(), BigDecimal.valueOf(item.getQuantity()),
                    money(item.getUnitPrice()), amount, amount,
                    "UNCONFIGURED", position));
            position += 10;
        }
        if (lineTotal.setScale(2, RoundingMode.HALF_UP).compareTo(subtotal) != 0) {
            throw new IllegalStateException("Order item lines do not reconcile to the persisted product subtotal");
        }

        if (billDiscount.signum() > 0) {
            components.add(new Component("BILL_DISCOUNT", "BILL_DISCOUNT", "ORDER", order.getOrderId(),
                    null, null, null, "UNCONFIGURED", "Bill discount", null, null, billDiscount, billDiscount.negate(),
                    "NOT_APPLICABLE", position));
            position += 10;
        }
        if (couponDiscount.signum() > 0) {
            components.add(new Component("COUPON_DISCOUNT", "COUPON_DISCOUNT", "ORDER", order.getOrderId(),
                    null, null, null, "UNCONFIGURED", "Coupon discount", null, null, couponDiscount, couponDiscount.negate(),
                    "NOT_APPLICABLE", position));
            position += 10;
        }
        if (deliveryFee.signum() > 0) {
            components.add(new Component("BUYER_DELIVERY_FEE", "BUYER_DELIVERY_FEE", "ORDER", order.getOrderId(),
                    null, null, null, "UNCONFIGURED", "Buyer delivery fee — supplier tax classification pending", null, null,
                    deliveryFee, deliveryFee, "UNCONFIGURED", position));
            position += 10;
        }

        if (money(platformFee).signum() > 0) {
            components.add(new Component("BUYER_PLATFORM_FEE", "BUYER_PLATFORM_FEE", "ORDER", order.getOrderId(),
                    null, null, null, "UNCONFIGURED", "Buyer platform fee", null, null, money(platformFee), money(platformFee), "UNCONFIGURED", position));
            position += 10;
        }
        components.add(new Component("ORDER_TOTAL", "ORDER_TOTAL", "ORDER", order.getOrderId(),
                null, null, null, "UNCONFIGURED", "Buyer order total", null, null, total, total, "UNCONFIGURED", position));

        return new Snapshot(subtotal, billDiscount, couponDiscount, deliveryFee, money(platformFee), ZERO, ZERO,
                total, "UNCONFIGURED", List.copyOf(components));
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }
}
