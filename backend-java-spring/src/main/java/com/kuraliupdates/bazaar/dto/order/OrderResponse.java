package com.kuraliupdates.bazaar.dto.order;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import java.util.List;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Order identifier in the order response response") String orderId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer name in the order response response") String buyerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer phone in the order response response") String buyerPhone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer email in the order response response") String buyerEmail,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery address in the order response response") String deliveryAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery locality in the order response response") String deliveryLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery latitude in the order response response") BigDecimal deliveryLatitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery longitude in the order response response") BigDecimal deliveryLongitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery place id in the order response response") String deliveryPlaceId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Seller identifier in the order response response") String sellerId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller name in the order response response") String sellerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller address in the order response response") String sellerAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller locality in the order response response") String sellerLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "checkout group id in the order response response") String checkoutGroupId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment status in the order response response") String fulfilmentStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment mode in the order response response") String fulfilmentMode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "subtotal in the order response response") BigDecimal subtotal,
        @io.swagger.v3.oas.annotations.media.Schema(description = "bill discount amount in the order response response") BigDecimal billDiscountAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "coupon discount amount in the order response response") BigDecimal couponDiscountAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "coupon code in the order response response") String couponCode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery fee in the order response response") BigDecimal deliveryFee,
        @io.swagger.v3.oas.annotations.media.Schema(description = "is free delivery in the order response response") Integer isFreeDelivery,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total amount in the order response response") BigDecimal totalAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "payment method in the order response response") String paymentMethod,
        @io.swagger.v3.oas.annotations.media.Schema(description = "payment status in the order response response") String paymentStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the order response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery agent id in the order response response") String deliveryAgentId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "distance km in the order response response") BigDecimal distanceKm,
        @io.swagger.v3.oas.annotations.media.Schema(description = "estimated delivery mins in the order response response") Integer estimatedDeliveryMins,
        @io.swagger.v3.oas.annotations.media.Schema(description = "placed at in the order response response") LocalDateTime placedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Last update timestamp in the order response response") LocalDateTime updatedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Response items in the order response response") List<OrderItemResponse> items
) {
    public static OrderResponse from(OrderEntity order) {
        return new OrderResponse(
                order.getOrderId(), order.getBuyerName(), order.getBuyerPhone(), order.getBuyerEmail(),
                order.getDeliveryAddress(), order.getDeliveryLocality(), order.getDeliveryLatitude(),
                order.getDeliveryLongitude(), order.getDeliveryPlaceId(),
                order.getSeller() == null ? null : order.getSeller().getSellerId(),
                order.getSeller() == null ? null : order.getSeller().getStoreName(),
                order.getSeller() == null ? null : order.getSeller().getAddress(),
                order.getSeller() == null ? null : order.getSeller().getLocality(),
                order.getCheckoutGroupId(), order.getFulfilmentStatus(), order.getFulfilmentMode(),
                order.getSubtotal(), order.getBillDiscountAmount(), order.getCouponDiscountAmount(),
                order.getCouponCode(), order.getDeliveryFee(), order.getIsFreeDelivery(),
                order.getTotalAmount(), order.getPaymentMethod(), order.getPaymentStatus(),
                order.getStatus(), order.getDeliveryAgent() == null ? null : order.getDeliveryAgent().getAgentId(),
                order.getDistanceKm(), order.getEstimatedDeliveryMins(), order.getPlacedAt(), order.getUpdatedAt(),
                order.getItems() == null ? List.of() : order.getItems().stream().map(OrderItemResponse::from).toList()
        );
    }
}
