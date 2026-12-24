package com.kuraliupdates.bazaar.dto.order;

public record OrderPlacementResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "order in the order placement response response") OrderResponse order,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Delivery OTP when exposed by the placement response in the order placement response response") String deliveryOtp
) {}
