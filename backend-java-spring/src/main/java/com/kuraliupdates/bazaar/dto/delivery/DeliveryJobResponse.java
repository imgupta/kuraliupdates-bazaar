package com.kuraliupdates.bazaar.dto.delivery;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Least-privilege view of an order for an authenticated delivery partner.
 * Deliberately excludes buyer email, payment/coupon details, discounts,
 * internal place IDs, delivery OTP and payout snapshots.
 */
public record DeliveryJobResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Order identifier in the delivery job response response") String orderId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer name in the delivery job response response") String buyerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "buyer phone in the delivery job response response") String buyerPhone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery address in the delivery job response response") String deliveryAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery locality in the delivery job response response") String deliveryLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery latitude in the delivery job response response") BigDecimal deliveryLatitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery longitude in the delivery job response response") BigDecimal deliveryLongitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller name in the delivery job response response") String sellerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller address in the delivery job response response") String sellerAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller locality in the delivery job response response") String sellerLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "checkout group id in the delivery job response response") String checkoutGroupId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment status in the delivery job response response") String fulfilmentStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment mode in the delivery job response response") String fulfilmentMode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the delivery job response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery agent id in the delivery job response response") String deliveryAgentId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "distance km in the delivery job response response") BigDecimal distanceKm,
        @io.swagger.v3.oas.annotations.media.Schema(description = "estimated delivery mins in the delivery job response response") Integer estimatedDeliveryMins,
        @io.swagger.v3.oas.annotations.media.Schema(description = "placed at in the delivery job response response") LocalDateTime placedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Last update timestamp in the delivery job response response") LocalDateTime updatedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Response items in the delivery job response response") List<DeliveryJobItemResponse> items
) {
    public static DeliveryJobResponse from(OrderEntity order) {
        return new DeliveryJobResponse(
                order.getOrderId(),
                order.getBuyerName(),
                order.getBuyerPhone(),
                order.getDeliveryAddress(),
                order.getDeliveryLocality(),
                order.getDeliveryLatitude(),
                order.getDeliveryLongitude(),
                order.getSeller() == null ? null : order.getSeller().getStoreName(),
                order.getSeller() == null ? null : order.getSeller().getAddress(),
                order.getSeller() == null ? null : order.getSeller().getLocality(),
                order.getCheckoutGroupId(),
                order.getFulfilmentStatus(),
                order.getFulfilmentMode(),
                order.getStatus(),
                order.getDeliveryAgent() == null ? null : order.getDeliveryAgent().getAgentId(),
                order.getDistanceKm(),
                order.getEstimatedDeliveryMins(),
                order.getPlacedAt(),
                order.getUpdatedAt(),
                order.getItems() == null ? List.of()
                        : order.getItems().stream().map(DeliveryJobItemResponse::from).toList()
        );
    }

    public record DeliveryJobItemResponse(@io.swagger.v3.oas.annotations.media.Schema(description = "product id in the delivery job item response response") String productId, @io.swagger.v3.oas.annotations.media.Schema(description = "title in the delivery job item response response") String title, @io.swagger.v3.oas.annotations.media.Schema(description = "quantity in the delivery job item response response") Integer quantity) {
        private static DeliveryJobItemResponse from(OrderItemEntity item) {
            return new DeliveryJobItemResponse(
                    item.getProduct() == null ? null : item.getProduct().getProductId(),
                    item.getProduct() == null ? null : item.getProduct().getTitle(),
                    item.getQuantity()
            );
        }
    }
}
