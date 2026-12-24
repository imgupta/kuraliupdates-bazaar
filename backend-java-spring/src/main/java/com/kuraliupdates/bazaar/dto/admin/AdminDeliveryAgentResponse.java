package com.kuraliupdates.bazaar.dto.admin;

import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Explicit admin-facing delivery partner contract. */
public record AdminDeliveryAgentResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "agent id in the admin delivery agent response response") String agentId, @io.swagger.v3.oas.annotations.media.Schema(description = "User identifier in the admin delivery agent response response") String userId, @io.swagger.v3.oas.annotations.media.Schema(description = "full name in the admin delivery agent response response") String fullName, @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the admin delivery agent response response") String phone, @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the admin delivery agent response response") String email, @io.swagger.v3.oas.annotations.media.Schema(description = "avatar url in the admin delivery agent response response") String avatarUrl,
        @io.swagger.v3.oas.annotations.media.Schema(description = "vehicle type in the admin delivery agent response response") String vehicleType, @io.swagger.v3.oas.annotations.media.Schema(description = "vehicle number in the admin delivery agent response response") String vehicleNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "license number in the admin delivery agent response response") String licenseNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the admin delivery agent response response") String status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "available for jobs in the admin delivery agent response response") Boolean availableForJobs, @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the admin delivery agent response response") BigDecimal rating, @io.swagger.v3.oas.annotations.media.Schema(description = "total trips in the admin delivery agent response response") Integer totalTrips, @io.swagger.v3.oas.annotations.media.Schema(description = "today earnings in the admin delivery agent response response") BigDecimal todayEarnings,
        @io.swagger.v3.oas.annotations.media.Schema(description = "total earnings in the admin delivery agent response response") BigDecimal totalEarnings, @io.swagger.v3.oas.annotations.media.Schema(description = "current locality in the admin delivery agent response response") String currentLocality, @io.swagger.v3.oas.annotations.media.Schema(description = "ward number in the admin delivery agent response response") String wardNumber, @io.swagger.v3.oas.annotations.media.Schema(description = "current latitude in the admin delivery agent response response") BigDecimal currentLatitude,
        @io.swagger.v3.oas.annotations.media.Schema(description = "current longitude in the admin delivery agent response response") BigDecimal currentLongitude, @io.swagger.v3.oas.annotations.media.Schema(description = "location updated at in the admin delivery agent response response") LocalDateTime locationUpdatedAt, @io.swagger.v3.oas.annotations.media.Schema(description = "registered at in the admin delivery agent response response") LocalDateTime registeredAt) {

    public static AdminDeliveryAgentResponse from(DeliveryAgentEntity agent) {
        return new AdminDeliveryAgentResponse(
                agent.getAgentId(), agent.getUserId(), agent.getFullName(), agent.getPhone(), agent.getEmail(),
                agent.getAvatarUrl(), agent.getVehicleType(), agent.getVehicleNumber(), agent.getLicenseNumber(),
                agent.getStatus(), agent.getAvailableForJobs(), agent.getRating(), agent.getTotalTrips(),
                agent.getTodayEarnings(), agent.getTotalEarnings(), agent.getCurrentLocality(), agent.getWardNumber(),
                agent.getCurrentLatitude(), agent.getCurrentLongitude(), agent.getLocationUpdatedAt(),
                agent.getRegisteredAt());
    }
}
