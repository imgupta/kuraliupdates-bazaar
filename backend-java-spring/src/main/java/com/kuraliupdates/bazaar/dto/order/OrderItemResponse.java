package com.kuraliupdates.bazaar.dto.order;

import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import java.math.BigDecimal;

public record OrderItemResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "item id in the order item response response") String itemId, @io.swagger.v3.oas.annotations.media.Schema(description = "product id in the order item response response") String productId, @io.swagger.v3.oas.annotations.media.Schema(description = "title in the order item response response") String title, @io.swagger.v3.oas.annotations.media.Schema(description = "quantity in the order item response response") Integer quantity,
        @io.swagger.v3.oas.annotations.media.Schema(description = "unit price in the order item response response") BigDecimal unitPrice, @io.swagger.v3.oas.annotations.media.Schema(description = "negotiated price in the order item response response") BigDecimal negotiatedPrice, @io.swagger.v3.oas.annotations.media.Schema(description = "total price in the order item response response") BigDecimal totalPrice
) {
    public static OrderItemResponse from(OrderItemEntity item) {
        return new OrderItemResponse(item.getItemId(), item.getProduct().getProductId(), item.getProduct().getTitle(),
                item.getQuantity(), item.getUnitPrice(), item.getNegotiatedPrice(), item.getTotalPrice());
    }
}
