package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "SELLERS")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SellerEntity {
    @Id @Column(name = "SELLER_ID", length = 64) @io.swagger.v3.oas.annotations.media.Schema(description = "Seller identifier in the seller response") private String sellerId;
    @Column(name = "USER_ID", nullable = false, unique = true, length = 64) @io.swagger.v3.oas.annotations.media.Schema(description = "User account identifier in the seller response") private String userId;
    @Column(name = "STORE_NAME", nullable = false, length = 255) @io.swagger.v3.oas.annotations.media.Schema(description = "store name in the seller response") private String storeName;
    @Column(name = "OWNER_NAME", nullable = false, length = 150) @io.swagger.v3.oas.annotations.media.Schema(description = "owner name in the seller response") private String ownerName;
    @Column(name = "EMAIL", nullable = false, unique = true, length = 255) @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the seller response") private String email;
    @Column(name = "PHONE", nullable = false, length = 30) @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the seller response") private String phone;
    @Column(name = "AVATAR_URL", length = 500) @io.swagger.v3.oas.annotations.media.Schema(description = "avatar url in the seller response") private String avatarUrl;
    @Column(name = "CATEGORY", nullable = false, length = 100) @io.swagger.v3.oas.annotations.media.Schema(description = "category in the seller response") private String category;
    @Column(name = "ADDRESS", nullable = false, length = 500) @io.swagger.v3.oas.annotations.media.Schema(description = "Address in the seller response") private String address;
    @Column(name = "LOCALITY", nullable = false, length = 150) @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the seller response") private String locality;
    @Column(name = "DISTANCE_KM", precision = 5, scale = 2) @io.swagger.v3.oas.annotations.media.Schema(description = "distance km in the seller response") private BigDecimal distanceKm;
    @Column(name = "LATITUDE", precision = 10, scale = 7) @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in the seller response") private BigDecimal latitude;
    @Column(name = "LONGITUDE", precision = 10, scale = 7) @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in the seller response") private BigDecimal longitude;
    @Column(name = "LOCATION_VERIFIED", nullable = false) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "location verified in the seller response") private Boolean locationVerified = false;
    @Column(name = "RATING", precision = 3, scale = 2) @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the seller response") private BigDecimal rating;
    @Column(name = "REVIEW_COUNT") @io.swagger.v3.oas.annotations.media.Schema(description = "review count in the seller response") private Integer reviewCount;
    @Column(name = "STATUS", nullable = false, length = 20) @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the seller response") private String status;
    @Column(name = "STORE_OPEN", nullable = false) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "store open in the seller response") private Boolean storeOpen = true;
    @Column(name = "COMPLAINT_SUSPENDED", nullable = false) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "complaint suspended in the seller response") private Boolean complaintSuspended = false;
    @Column(name = "COMPLAINT_SUSPENDED_AT") @io.swagger.v3.oas.annotations.media.Schema(description = "complaint suspended at in the seller response") private LocalDateTime complaintSuspendedAt;
    @Column(name = "COMPLAINT_SUSPENSION_REASON", length = 500) @io.swagger.v3.oas.annotations.media.Schema(description = "complaint suspension reason in the seller response") private String complaintSuspensionReason;
    @Column(name = "COD_ENABLED", nullable = false) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "cod enabled in the seller response") private Boolean codEnabled = true;
    @Column(name = "GST_NUMBER", length = 50) @io.swagger.v3.oas.annotations.media.Schema(description = "gst number in the seller response") private String gstNumber;
    @Column(name = "FSSAI_NUMBER", length = 50) @io.swagger.v3.oas.annotations.media.Schema(description = "fssai number in the seller response") private String fssaiNumber;
    @Column(name = "MIN_ORDER_FREE_DELIVERY", precision = 10, scale = 2) @io.swagger.v3.oas.annotations.media.Schema(description = "min order for free delivery in the seller response") private BigDecimal minOrderForFreeDelivery;
    @Column(name = "BASE_DELIVERY_FEE", precision = 10, scale = 2) @io.swagger.v3.oas.annotations.media.Schema(description = "base delivery fee in the seller response") private BigDecimal baseDeliveryFee;
    @Lob @Column(name = "DESCRIPTION") @io.swagger.v3.oas.annotations.media.Schema(description = "description in the seller response") private String description;
    @Column(name = "REGISTERED_AT") @io.swagger.v3.oas.annotations.media.Schema(description = "Registration timestamp in the seller response") private LocalDateTime registeredAt;
    @Column(name = "APPROVED_AT") @io.swagger.v3.oas.annotations.media.Schema(description = "approved at in the seller response") private LocalDateTime approvedAt;
    @Column(name = "BUSINESS_TYPE", length = 30) @io.swagger.v3.oas.annotations.media.Schema(description = "business type in the seller response") private String businessType;
    @Column(name = "REGISTERED_BUSINESS_NAME", length = 255) @io.swagger.v3.oas.annotations.media.Schema(description = "registered business name in the seller response") private String registeredBusinessName;
    @Column(name = "SHOP_NUMBER", length = 80) @io.swagger.v3.oas.annotations.media.Schema(description = "shop number in the seller response") private String shopNumber;
    @Column(name = "WARD_NUMBER", length = 40) @io.swagger.v3.oas.annotations.media.Schema(description = "ward number in the seller response") private String wardNumber;
    @Column(name = "STREET_LOCALITY", length = 255) @io.swagger.v3.oas.annotations.media.Schema(description = "street locality in the seller response") private String streetLocality;
    @Column(name = "PIN_CODE", length = 6) @io.swagger.v3.oas.annotations.media.Schema(description = "pin code in the seller response") private String pinCode;
    @Column(name = "LANDMARK", length = 255) @io.swagger.v3.oas.annotations.media.Schema(description = "landmark in the seller response") private String landmark;
    @Column(name = "GST_VERIFICATION_STATUS", nullable = false, length = 20) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "gst verification status in the seller response") private String gstVerificationStatus = "NOT_SUBMITTED";
    @Column(name = "FSSAI_VERIFICATION_STATUS", nullable = false, length = 20) @Builder.Default @io.swagger.v3.oas.annotations.media.Schema(description = "fssai verification status in the seller response") private String fssaiVerificationStatus = "NOT_SUBMITTED";
    @Column(name = "FSSAI_LICENSE_TYPE", length = 40) @io.swagger.v3.oas.annotations.media.Schema(description = "fssai license type in the seller response") private String fssaiLicenseType;
    @Column(name = "FSSAI_EXPIRY_DATE") @io.swagger.v3.oas.annotations.media.Schema(description = "fssai expiry date in the seller response") private java.time.LocalDate fssaiExpiryDate;
    @Column(name = "OPENING_TIME", length = 5) @io.swagger.v3.oas.annotations.media.Schema(description = "opening time in the seller response") private String openingTime;
    @Column(name = "CLOSING_TIME", length = 5) @io.swagger.v3.oas.annotations.media.Schema(description = "closing time in the seller response") private String closingTime;
    @Column(name = "WEEKLY_CLOSED_DAY", length = 20) @io.swagger.v3.oas.annotations.media.Schema(description = "weekly closed day in the seller response") private String weeklyClosedDay;
    @Column(name = "PREPARATION_MINUTES") @io.swagger.v3.oas.annotations.media.Schema(description = "preparation minutes in the seller response") private Integer preparationMinutes;
    @Column(name = "AGREEMENT_VERSION", length = 40) @io.swagger.v3.oas.annotations.media.Schema(description = "agreement version in the seller response") private String agreementVersion;
    @Column(name = "AGREEMENT_ACCEPTED_AT") @io.swagger.v3.oas.annotations.media.Schema(description = "agreement accepted at in the seller response") private LocalDateTime agreementAcceptedAt;
    @Column(name = "AGREEMENT_ACCEPTED_IP", length = 64) @io.swagger.v3.oas.annotations.media.Schema(description = "agreement accepted ip in the seller response") private String agreementAcceptedIp;
    @Column(name = "E2E_RUN_ID", length = 80) @io.swagger.v3.oas.annotations.media.Schema(description = "Synthetic E2E run identifier when present in the seller response") private String e2eRunId;

    @JsonIgnore
    @OneToMany(mappedBy = "seller", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default private List<ProductEntity> products = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "seller", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default private List<BillDiscountEntity> billDiscounts = new ArrayList<>();
}
