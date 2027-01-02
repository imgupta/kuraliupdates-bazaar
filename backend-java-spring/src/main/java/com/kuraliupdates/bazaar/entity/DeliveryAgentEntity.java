package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "DELIVERY_AGENTS")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryAgentEntity {

    @Id
    @Column(name = "AGENT_ID", length = 64)
    @io.swagger.v3.oas.annotations.media.Schema(description = "Delivery agent identifier in the delivery agent response") private String agentId;

    @Column(name = "USER_ID", nullable = false, unique = true, length = 64)
    @io.swagger.v3.oas.annotations.media.Schema(description = "User account identifier in the delivery agent response") private String userId;

    @Column(name = "FULL_NAME", nullable = false, length = 150)
    @io.swagger.v3.oas.annotations.media.Schema(description = "full name in the delivery agent response") private String fullName;

    @Column(name = "PHONE", nullable = false, unique = true, length = 30)
    @io.swagger.v3.oas.annotations.media.Schema(description = "Phone number in the delivery agent response") private String phone;

    @Column(name = "EMAIL", nullable = false, unique = true)
    @io.swagger.v3.oas.annotations.media.Schema(description = "Email address in the delivery agent response") private String email;

    @Column(name = "AVATAR_URL", length = 500)
    @io.swagger.v3.oas.annotations.media.Schema(description = "avatar url in the delivery agent response") private String avatarUrl;

    @Column(name = "VEHICLE_TYPE", nullable = false, length = 50)
    @io.swagger.v3.oas.annotations.media.Schema(description = "vehicle type in the delivery agent response") private String vehicleType;

    @Column(name = "VEHICLE_NUMBER", nullable = false, length = 50)
    @io.swagger.v3.oas.annotations.media.Schema(description = "vehicle number in the delivery agent response") private String vehicleNumber;

    @Column(name = "LICENSE_NUMBER", nullable = false, length = 50)
    @io.swagger.v3.oas.annotations.media.Schema(description = "license number in the delivery agent response") private String licenseNumber;

    @Column(name = "STATUS", length = 20)
    @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the delivery agent response") private String status;

    @Column(name = "AVAILABLE_FOR_JOBS", nullable = false)
    @Builder.Default
    @io.swagger.v3.oas.annotations.media.Schema(description = "available for jobs in the delivery agent response") private Boolean availableForJobs = true;

    @Column(name = "RATING", precision = 3, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "rating in the delivery agent response") private BigDecimal rating;

    @Column(name = "TOTAL_TRIPS")
    @io.swagger.v3.oas.annotations.media.Schema(description = "total trips in the delivery agent response") private Integer totalTrips;

    @Column(name = "TODAY_EARNINGS", precision = 10, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "today earnings in the delivery agent response") private BigDecimal todayEarnings;

    @Column(name = "TOTAL_EARNINGS", precision = 12, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "total earnings in the delivery agent response") private BigDecimal totalEarnings;

    @Column(name = "CURRENT_LOCALITY", nullable = false, length = 150)
    @io.swagger.v3.oas.annotations.media.Schema(description = "current locality in the delivery agent response") private String currentLocality;

    @Column(name = "WARD_NUMBER", length = 30)
    @io.swagger.v3.oas.annotations.media.Schema(description = "ward number in the delivery agent response") private String wardNumber;

    @Column(name = "CURRENT_LATITUDE", precision = 10, scale = 7)
    @io.swagger.v3.oas.annotations.media.Schema(description = "current latitude in the delivery agent response") private BigDecimal currentLatitude;

    @Column(name = "CURRENT_LONGITUDE", precision = 10, scale = 7)
    @io.swagger.v3.oas.annotations.media.Schema(description = "current longitude in the delivery agent response") private BigDecimal currentLongitude;

    @Column(name = "LOCATION_UPDATED_AT")
    @io.swagger.v3.oas.annotations.media.Schema(description = "location updated at in the delivery agent response") private LocalDateTime locationUpdatedAt;

    @Column(name = "REGISTERED_AT")
    @io.swagger.v3.oas.annotations.media.Schema(description = "Registration timestamp in the delivery agent response") private LocalDateTime registeredAt;
}
