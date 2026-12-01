package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Singleton delivery and multi-seller checkout configuration. */
@Entity
@Table(name = "DELIVERY_CONFIGURATION")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryConfigurationEntity {
    @Id
    @Column(name = "CONFIG_ID", nullable = false, precision = 1, scale = 0)
    private Integer configId;

    @Column(name = "NEARBY_RADIUS_KM", nullable = false, precision = 5, scale = 2)
    private BigDecimal nearbyRadiusKm;

    @Column(name = "MAX_SELLERS_PER_BATCH", nullable = false, precision = 2, scale = 0)
    private Integer maxSellersPerBatch;

    @Column(name = "MAX_ROUTE_KM", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxRouteKm;

    @Column(name = "CUSTOMER_BASE_FEE", nullable = false, precision = 10, scale = 2)
    private BigDecimal customerBaseFee;

    @Column(name = "CUSTOMER_PER_KM_FEE", nullable = false, precision = 10, scale = 2)
    private BigDecimal customerPerKmFee;

    @Column(name = "RIDER_BASE_PAYOUT", nullable = false, precision = 10, scale = 2)
    private BigDecimal riderBasePayout;

    @Column(name = "RIDER_PER_KM_PAYOUT", nullable = false, precision = 10, scale = 2)
    private BigDecimal riderPerKmPayout;

    @Column(name = "MAX_WAIT_MINUTES", nullable = false, precision = 3, scale = 0)
    private Integer maxWaitMinutes;

    @Column(name = "BATCH_ENABLED", nullable = false, precision = 1, scale = 0)
    private Integer batchEnabled;

    @Column(name = "FLEXIBLE_FALLBACK", nullable = false, precision = 1, scale = 0)
    private Integer flexibleFallback;

    @Column(name = "STORE_PICKUP_ENABLED", nullable = false, precision = 1, scale = 0)
    private Integer storePickupEnabled;

    @Column(name = "UPDATED_AT", nullable = false)
    private LocalDateTime updatedAt;
}
