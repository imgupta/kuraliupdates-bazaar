package com.kuraliupdates.bazaar.dto.order;

/** Checkout confirmation contains the order only; delivery OTP is withheld until handover tracking. */
public record OrderPlacementResponse(OrderResponse order) {}
