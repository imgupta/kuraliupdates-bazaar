package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ORDERS")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OrderEntity {
    @Id @Column(name = "ORDER_ID", length = 64) private String orderId;
    @Column(name = "BUYER_NAME", nullable = false, length = 150) private String buyerName;
    @Column(name = "BUYER_PHONE", nullable = false, length = 30) private String buyerPhone;
    @Column(name = "BUYER_EMAIL", length = 255) private String buyerEmail;
    @Column(name = "BUYER_USER_ID", length = 64) private String buyerUserId;
    @Column(name = "DELIVERY_ADDRESS", nullable = false, length = 500) private String deliveryAddress;
    @Column(name = "DELIVERY_LOCALITY", nullable = false, length = 150) private String deliveryLocality;
    @Column(name = "DELIVERY_LATITUDE", precision = 10, scale = 7) private BigDecimal deliveryLatitude;
    @Column(name = "DELIVERY_LONGITUDE", precision = 10, scale = 7) private BigDecimal deliveryLongitude;
    @Column(name = "DELIVERY_PLACE_ID", length = 255) private String deliveryPlaceId;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "SELLER_ID", nullable = false)
    private SellerEntity seller;

    @Column(name = "CHECKOUT_GROUP_ID", length = 64) private String checkoutGroupId;
    @Column(name = "FULFILMENT_STATUS", length = 40) private String fulfilmentStatus;
    @Column(name = "FULFILMENT_MODE", nullable = false, length = 20) private String fulfilmentMode;
    @Column(name = "RIDER_PAYOUT_SNAPSHOT", precision = 10, scale = 2) private BigDecimal riderPayoutSnapshot;
    @Column(name = "RIDER_PAYOUT_SNAPSHOTTED_AT") private LocalDateTime riderPayoutSnapshottedAt;
    @Column(name = "SELLER_DELIVERY_CHARGE_SNAPSHOT", precision = 12, scale = 2) private BigDecimal sellerDeliveryChargeSnapshot;
    @Column(name = "KU_DELIVERY_COMMISSION_RATE_SNAPSHOT", precision = 7, scale = 4) private BigDecimal kuDeliveryCommissionRateSnapshot;
    @Column(name = "KU_DELIVERY_COMMISSION_SNAPSHOT", precision = 12, scale = 2) private BigDecimal kuDeliveryCommissionSnapshot;
    @Column(name = "RIDER_PAYOUT_AMOUNT_SNAPSHOT", precision = 12, scale = 2) private BigDecimal riderPayoutAmountSnapshot;
    @Builder.Default
    @Column(name = "DELIVERY_ECONOMICS_STATUS", nullable = false, length = 20)
    private String deliveryEconomicsStatus = "UNCONFIGURED";
    @Column(name = "COMBINED_DELIVERY_BATCH_ID", length = 64) private String combinedDeliveryBatchId;
    @Column(name = "SUBTOTAL", nullable = false, precision = 10, scale = 2) private BigDecimal subtotal;
    @Column(name = "BILL_DISCOUNT_AMOUNT", precision = 10, scale = 2) private BigDecimal billDiscountAmount;
    @Column(name = "COUPON_DISCOUNT_AMOUNT", precision = 10, scale = 2) private BigDecimal couponDiscountAmount;
    @Column(name = "COUPON_CODE", length = 50) private String couponCode;
    @Column(name = "DELIVERY_FEE", precision = 10, scale = 2) private BigDecimal deliveryFee;
    @Column(name = "IS_FREE_DELIVERY") private Integer isFreeDelivery;
    @Column(name = "TOTAL_AMOUNT", nullable = false, precision = 10, scale = 2) private BigDecimal totalAmount;
    @Column(name = "PAYMENT_METHOD", nullable = false, length = 30) private String paymentMethod;
    @Column(name = "PAYMENT_STATUS", length = 30) private String paymentStatus;
    @Column(name = "STATUS", length = 40) private String status;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "DELIVERY_AGENT_ID")
    private DeliveryAgentEntity deliveryAgent;

    @Column(name = "DELIVERY_OTP", nullable = false, length = 6) private String deliveryOtp;
    @Column(name = "DISTANCE_KM", precision = 5, scale = 2) private BigDecimal distanceKm;
    @Column(name = "ESTIMATED_DELIVERY_MINS") private Integer estimatedDeliveryMins;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItemEntity> items = new ArrayList<>();

    @Column(name = "E2E_RUN_ID", length = 80) private String e2eRunId;
    @Column(name = "PLACED_AT") private LocalDateTime placedAt;
    @Column(name = "DELIVERED_AT") private LocalDateTime deliveredAt;
    @Column(name = "UPDATED_AT") private LocalDateTime updatedAt;
}
