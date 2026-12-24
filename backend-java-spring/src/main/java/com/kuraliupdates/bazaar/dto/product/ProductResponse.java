package com.kuraliupdates.bazaar.dto.product;

import com.kuraliupdates.bazaar.entity.ProductEntity;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

public record ProductResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "product id in the product response response") String productId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Seller identifier in the product response response") String sellerId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller in the product response response") SellerSummary seller,
        @io.swagger.v3.oas.annotations.media.Schema(description = "title in the product response response") String title,
        @io.swagger.v3.oas.annotations.media.Schema(description = "category in the product response response") String category,
        @io.swagger.v3.oas.annotations.media.Schema(description = "description in the product response response") String description,
        @io.swagger.v3.oas.annotations.media.Schema(description = "image url in the product response response") String imageUrl,
        @io.swagger.v3.oas.annotations.media.Schema(description = "mrp in the product response response") BigDecimal mrp,
        @io.swagger.v3.oas.annotations.media.Schema(description = "seller price in the product response response") BigDecimal sellerPrice,
        @io.swagger.v3.oas.annotations.media.Schema(description = "additional discount percent in the product response response") BigDecimal additionalDiscountPercent,
        @io.swagger.v3.oas.annotations.media.Schema(description = "effective price in the product response response") BigDecimal effectivePrice,
        @io.swagger.v3.oas.annotations.media.Schema(description = "stock in the product response response") Integer stock,
        @io.swagger.v3.oas.annotations.media.Schema(description = "unit in the product response response") String unit,
        @io.swagger.v3.oas.annotations.media.Schema(description = "tags in the product response response") List<String> tags,
        @io.swagger.v3.oas.annotations.media.Schema(description = "is featured in the product response response") Integer isFeatured
) {
    public static ProductResponse from(ProductEntity product) {
        var seller = product.getSeller();
        List<String> tagList = product.getTags() == null || product.getTags().isBlank()
                ? List.of()
                : Arrays.stream(product.getTags().split(","))
                    .map(String::trim).filter(s -> !s.isBlank()).toList();

        return new ProductResponse(
                product.getProductId(),
                seller == null ? null : seller.getSellerId(),
                seller == null ? null : new SellerSummary(
                        seller.getSellerId(), seller.getStoreName(), seller.getLocality(),
                        seller.getDistanceKm(), seller.getRating(),
                        seller.getBaseDeliveryFee(), seller.getMinOrderForFreeDelivery()),
                product.getTitle(), product.getCategory(), product.getDescription(),
                product.getImageUrl(), product.getMrp(), product.getSellerPrice(),
                product.getAdditionalDiscountPercent(), product.getEffectivePrice(),
                product.getStock(), product.getUnit(), tagList, product.getIsFeatured());
    }

    public record SellerSummary(
            String sellerId,
            String name,
            String locality,
            BigDecimal distanceKm,
            BigDecimal rating,
        BigDecimal baseDeliveryFee,
        BigDecimal minOrderForFreeDelivery
    ) {}
}
