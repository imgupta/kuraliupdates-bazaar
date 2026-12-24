package com.kuraliupdates.bazaar.dto.auth;

import com.kuraliupdates.bazaar.dto.address.AddressResponse;
import com.kuraliupdates.bazaar.entity.UserEntity;

import java.math.BigDecimal;
import java.util.List;

public record UserResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "User identifier in the user response response") String userId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the user response response") String email,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the user response response") String phone,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Name in the user response response") String name,
        @io.swagger.v3.oas.annotations.media.Schema(description = "role in the user response response") String role,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Locality in the user response response") String locality,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Address in the user response response") String address,
        @io.swagger.v3.oas.annotations.media.Schema(description = "address line1 in the user response response") String addressLine1,
        @io.swagger.v3.oas.annotations.media.Schema(description = "landmark in the user response response") String landmark,
        @io.swagger.v3.oas.annotations.media.Schema(description = "formatted address in the user response response") String formattedAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "place id in the user response response") String placeId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in the user response response") BigDecimal latitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in the user response response") BigDecimal longitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Verification flag in the user response response") Integer isVerified,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Administrator flag in the user response response") Integer isAdmin,
        @io.swagger.v3.oas.annotations.media.Schema(description = "avatar url in the user response response") String avatarUrl,
        @io.swagger.v3.oas.annotations.media.Schema(description = "addresses in the user response response") List<AddressResponse> addresses,
        String sellerId,
        String deliveryAgentId
) {
    public UserResponse(String userId, String email, String phone, String name, String role, String locality, String address,
            String addressLine1, String landmark, String formattedAddress, String placeId, BigDecimal latitude, BigDecimal longitude,
            Integer isVerified, Integer isAdmin, String avatarUrl, List<AddressResponse> addresses) {
        this(userId, email, phone, name, role, locality, address, addressLine1, landmark, formattedAddress, placeId,
                latitude, longitude, isVerified, isAdmin, avatarUrl, addresses, null, null);
    }
    public static UserResponse from(UserEntity user, List<AddressResponse> addresses) {
        return from(user, addresses, null, null);
    }

    public static UserResponse from(UserEntity user, List<AddressResponse> addresses, String sellerId, String deliveryAgentId) {
        return new UserResponse(
                user.getUserId(), user.getEmail(), user.getPhone(), user.getName(),
                user.getRole(), user.getLocality(), user.getAddress(), user.getAddressLine1(),
                user.getLandmark(), user.getFormattedAddress(), user.getPlaceId(),
                user.getLatitude(), user.getLongitude(), user.getIsVerified(), user.getIsAdmin(),
                user.getAvatarUrl(), addresses, sellerId, deliveryAgentId
        );
    }
}
