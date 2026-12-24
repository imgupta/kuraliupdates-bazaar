package com.kuraliupdates.bazaar.dto.admin;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Explicit admin-facing seller contract; excludes internal proxy IP and E2E run metadata. */
public record AdminSellerResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Seller identifier in the admin seller response response") String sellerId, @io.swagger.v3.oas.annotations.media.Schema(description = "User identifier in the admin seller response response") String userId, @io.swagger.v3.oas.annotations.media.Schema(description = "store name in the admin seller response response") String storeName, @io.swagger.v3.oas.annotations.media.Schema(description = "owner name in the admin seller response response") String ownerName, @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the admin seller response response") String email, @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the admin seller response response") String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "avatar url in the admin seller response response") String avatarUrl, @io.swagger.v3.oas.annotations.media.Schema(description = "category in the admin seller response response") String category, @io.swagger.v3.oas.annotations.media.Schema(description = "Address in the admin seller response response") String address, @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the admin seller response response") String locality, @io.swagger.v3.oas.annotations.media.Schema(description = "distance km in the admin seller response response") BigDecimal distanceKm,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in the admin seller response response") BigDecimal latitude, @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in the admin seller response response") BigDecimal longitude, @io.swagger.v3.oas.annotations.media.Schema(description = "location verified in the admin seller response response") Boolean locationVerified, @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the admin seller response response") BigDecimal rating,
        @io.swagger.v3.oas.annotations.media.Schema(description = "review count in the admin seller response response") Integer reviewCount, @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the admin seller response response") String status, @io.swagger.v3.oas.annotations.media.Schema(description = "store open in the admin seller response response") Boolean storeOpen, @io.swagger.v3.oas.annotations.media.Schema(description = "gst number in the admin seller response response") String gstNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "fssai number in the admin seller response response") String fssaiNumber,
        @io.swagger.v3.oas.annotations.media.Schema(description = "min order for free delivery in the admin seller response response") BigDecimal minOrderForFreeDelivery, @io.swagger.v3.oas.annotations.media.Schema(description = "base delivery fee in the admin seller response response") BigDecimal baseDeliveryFee, @io.swagger.v3.oas.annotations.media.Schema(description = "description in the admin seller response response") String description,
        @io.swagger.v3.oas.annotations.media.Schema(description = "registered at in the admin seller response response") LocalDateTime registeredAt, @io.swagger.v3.oas.annotations.media.Schema(description = "approved at in the admin seller response response") LocalDateTime approvedAt, @io.swagger.v3.oas.annotations.media.Schema(description = "business type in the admin seller response response") String businessType,
        @io.swagger.v3.oas.annotations.media.Schema(description = "registered business name in the admin seller response response") String registeredBusinessName, @io.swagger.v3.oas.annotations.media.Schema(description = "shop number in the admin seller response response") String shopNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "ward number in the admin seller response response") String wardNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "street locality in the admin seller response response") String streetLocality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "pin code in the admin seller response response") String pinCode, @io.swagger.v3.oas.annotations.media.Schema(description = "landmark in the admin seller response response") String landmark, @io.swagger.v3.oas.annotations.media.Schema(description = "gst verification status in the admin seller response response") String gstVerificationStatus, @io.swagger.v3.oas.annotations.media.Schema(description = "fssai verification status in the admin seller response response") String fssaiVerificationStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "fssai license type in the admin seller response response") String fssaiLicenseType, @io.swagger.v3.oas.annotations.media.Schema(description = "fssai expiry date in the admin seller response response") LocalDate fssaiExpiryDate, @io.swagger.v3.oas.annotations.media.Schema(description = "opening time in the admin seller response response") String openingTime, @io.swagger.v3.oas.annotations.media.Schema(description = "closing time in the admin seller response response") String closingTime,
        @io.swagger.v3.oas.annotations.media.Schema(description = "weekly closed day in the admin seller response response") String weeklyClosedDay, @io.swagger.v3.oas.annotations.media.Schema(description = "preparation minutes in the admin seller response response") Integer preparationMinutes, @io.swagger.v3.oas.annotations.media.Schema(description = "agreement version in the admin seller response response") String agreementVersion,
        @io.swagger.v3.oas.annotations.media.Schema(description = "agreement accepted at in the admin seller response response") LocalDateTime agreementAcceptedAt) {

    public static AdminSellerResponse from(SellerEntity seller) {
        return new AdminSellerResponse(
                seller.getSellerId(), seller.getUserId(), seller.getStoreName(), seller.getOwnerName(),
                seller.getEmail(), seller.getPhone(), seller.getAvatarUrl(), seller.getCategory(),
                seller.getAddress(), seller.getLocality(), seller.getDistanceKm(), seller.getLatitude(),
                seller.getLongitude(), seller.getLocationVerified(), seller.getRating(), seller.getReviewCount(),
                seller.getStatus(), seller.getStoreOpen(), seller.getGstNumber(), seller.getFssaiNumber(),
                seller.getMinOrderForFreeDelivery(), seller.getBaseDeliveryFee(), seller.getDescription(),
                seller.getRegisteredAt(), seller.getApprovedAt(), seller.getBusinessType(),
                seller.getRegisteredBusinessName(), seller.getShopNumber(), seller.getWardNumber(),
                seller.getStreetLocality(), seller.getPinCode(), seller.getLandmark(),
                seller.getGstVerificationStatus(), seller.getFssaiVerificationStatus(),
                seller.getFssaiLicenseType(), seller.getFssaiExpiryDate(), seller.getOpeningTime(),
                seller.getClosingTime(), seller.getWeeklyClosedDay(), seller.getPreparationMinutes(),
                seller.getAgreementVersion(), seller.getAgreementAcceptedAt());
    }
}
