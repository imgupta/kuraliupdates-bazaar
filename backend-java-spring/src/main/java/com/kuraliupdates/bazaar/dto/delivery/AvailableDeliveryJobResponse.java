package com.kuraliupdates.bazaar.dto.delivery;

import com.kuraliupdates.bazaar.entity.OrderEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Public-to-eligible-riders preview of an unclaimed job.
 * Exact buyer contact/address/location is withheld until assignment succeeds.
 */
public record AvailableDeliveryJobResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Order identifier in the available delivery job response response") String orderId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "delivery locality in the available delivery job response response") String deliveryLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller name in the available delivery job response response") String sellerName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller address in the available delivery job response response") String sellerAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller locality in the available delivery job response response") String sellerLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "checkout group id in the available delivery job response response") String checkoutGroupId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment status in the available delivery job response response") String fulfilmentStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fulfilment mode in the available delivery job response response") String fulfilmentMode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the available delivery job response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "distance km in the available delivery job response response") BigDecimal distanceKm,
        @io.swagger.v3.oas.annotations.media.Schema(description = "estimated delivery mins in the available delivery job response response") Integer estimatedDeliveryMins,
        @io.swagger.v3.oas.annotations.media.Schema(description = "placed at in the available delivery job response response") LocalDateTime placedAt
) {
    public static AvailableDeliveryJobResponse from(OrderEntity order) {
        return new AvailableDeliveryJobResponse(
                order.getOrderId(),
                order.getDeliveryLocality(),
                order.getSeller() == null ? null : order.getSeller().getStoreName(),
                order.getSeller() == null ? null : order.getSeller().getAddress(),
                order.getSeller() == null ? null : order.getSeller().getLocality(),
                order.getCheckoutGroupId(),
                order.getFulfilmentStatus(),
                order.getFulfilmentMode(),
                order.getStatus(),
                order.getDistanceKm(),
                order.getEstimatedDeliveryMins(),
                order.getPlacedAt()
        );
    }
}
