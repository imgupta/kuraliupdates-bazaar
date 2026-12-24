package com.kuraliupdates.bazaar.dto.address;

import com.kuraliupdates.bazaar.entity.UserAddressEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AddressResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "address id in the address response response") String addressId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "label in the address response response") String label,
        @io.swagger.v3.oas.annotations.media.Schema(description = "address line1 in the address response response") String addressLine1,
        @io.swagger.v3.oas.annotations.media.Schema(description = "landmark in the address response response") String landmark,
        @io.swagger.v3.oas.annotations.media.Schema(description = "formatted address in the address response response") String formattedAddress,
        @io.swagger.v3.oas.annotations.media.Schema(description = "place id in the address response response") String placeId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in the address response response") BigDecimal latitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in the address response response") BigDecimal longitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "is default in the address response response") Integer isDefault,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Creation timestamp in the address response response") LocalDateTime createdAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Last update timestamp in the address response response") LocalDateTime updatedAt
) {
    public static AddressResponse from(UserAddressEntity entity) {
        return new AddressResponse(
                entity.getAddressId(), entity.getLabel(), entity.getAddressLine1(),
                entity.getLandmark(), entity.getFormattedAddress(), entity.getPlaceId(),
                entity.getLatitude(), entity.getLongitude(), entity.getIsDefault(),
                entity.getCreatedAt(), entity.getUpdatedAt()
        );
    }
}
