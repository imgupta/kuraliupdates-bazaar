package com.kuraliupdates.bazaar.dto.admin;

import java.math.BigDecimal;
import java.util.List;

public record AdminAnalyticsResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "total stores in the admin analytics response response") long totalStores,
        @io.swagger.v3.oas.annotations.media.Schema(description = "approved stores in the admin analytics response response") long approvedStores,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total products in the admin analytics response response") long totalProducts,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total orders in the admin analytics response response") long totalOrders,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total gmv in the admin analytics response response") BigDecimal totalGmv,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total buyers in the admin analytics response response") long totalBuyers,
        @io.swagger.v3.oas.annotations.media.Schema(description = "active delivery agents in the admin analytics response response") long activeDeliveryAgents,
        @io.swagger.v3.oas.annotations.media.Schema(description = "categories in the admin analytics response response") List<CategoryMetric> categories,
        @io.swagger.v3.oas.annotations.media.Schema(description = "localities in the admin analytics response response") List<LocalityMetric> localities
) {
    public record CategoryMetric(
            @io.swagger.v3.oas.annotations.media.Schema(description = "category in the category metric response") String category,
            @io.swagger.v3.oas.annotations.media.Schema(description = "product count in the category metric response") long productCount,
            @io.swagger.v3.oas.annotations.media.Schema(description = "order count in the category metric response") long orderCount,
            @io.swagger.v3.oas.annotations.media.Schema(description = "revenue in the category metric response") BigDecimal revenue
    ) {}

    public record LocalityMetric(
            @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the locality metric response") String locality,
            @io.swagger.v3.oas.annotations.media.Schema(description = "seller count in the locality metric response") long sellerCount,
            @io.swagger.v3.oas.annotations.media.Schema(description = "product count in the locality metric response") long productCount,
            @io.swagger.v3.oas.annotations.media.Schema(description = "order count in the locality metric response") long orderCount
    ) {}
}
