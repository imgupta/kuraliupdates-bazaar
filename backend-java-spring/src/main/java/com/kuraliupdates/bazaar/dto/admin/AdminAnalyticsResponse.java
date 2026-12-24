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
            String category,
            long productCount,
            long orderCount,
            BigDecimal revenue
    ) {}

    public record LocalityMetric(
            String locality,
            long sellerCount,
            long productCount,
            long orderCount
    ) {}
}
