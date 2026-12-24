package com.kuraliupdates.bazaar.dto.order;

import java.util.List;

/** Atomic buyer checkout represented by one seller-owned order per store. */
public record MultiSellerOrderPlacementResponse(@io.swagger.v3.oas.annotations.media.Schema(description = "checkout group id in the multi seller order placement response response") String checkoutGroupId, @io.swagger.v3.oas.annotations.media.Schema(description = "orders in the multi seller order placement response response") List<OrderPlacementResponse> orders) {}
