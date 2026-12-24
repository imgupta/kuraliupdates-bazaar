package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminSellerLocationReviewService {
    private final SellerRepository sellerRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public Map<String, Object> verifySellerLocation(String sellerId, Map<String, Object> payload, UserEntity actor) {
        if (payload == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A location review payload is required");
        }
        Object reasonValue = payload.get("reason");
        if (reasonValue != null && !(reasonValue instanceof String)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review reason must be text");
        }
        SellerEntity seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seller not found"));
        Object latValue = payload.get("latitude");
        Object lngValue = payload.get("longitude");
        if (latValue != null || lngValue != null) {
            if (!(latValue instanceof Number) || !(lngValue instanceof Number)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both numeric latitude and longitude are required");
            }
            double lat = ((Number) latValue).doubleValue();
            double lng = ((Number) lngValue).doubleValue();
            if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates are outside valid latitude/longitude ranges");
            }
            seller.setLatitude(BigDecimal.valueOf(lat));
            seller.setLongitude(BigDecimal.valueOf(lng));
        }
        Object verifiedValue = payload.get("verified");
        if (!(verifiedValue instanceof Boolean verified)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The verified field must be an explicit Boolean");
        }
        if (verified && (seller.getLatitude() == null || seller.getLongitude() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be saved before verification");
        }
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Authenticated admin identity is required");
        }
        String reason = reasonValue == null ? "" : ((String) reasonValue).trim();
        if (!verified && reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required when rejecting a seller location");
        }
        if (reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review reason must be at most 500 characters");
        }
        boolean wasVerified = Boolean.TRUE.equals(seller.getLocationVerified());
        seller.setLocationVerified(verified);
        sellerRepository.save(seller);
        jdbcTemplate.update("""
                INSERT INTO ADMIN_ACCOUNT_AUDIT
                  (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
                   ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                seller.getUserId(), seller.getEmail(),
                verified ? "SELLER_LOCATION_APPROVED" : "SELLER_LOCATION_REJECTED",
                wasVerified ? "VERIFIED" : "PENDING", verified ? "VERIFIED" : "REJECTED",
                reason.isBlank() ? "Admin verified the seller's submitted store coordinates" : reason,
                LocalDateTime.now());
        return Map.of("sellerId", sellerId, "latitude", seller.getLatitude() == null ? "" : seller.getLatitude(),
                "longitude", seller.getLongitude() == null ? "" : seller.getLongitude(), "locationVerified", verified,
                "reviewStatus", verified ? "APPROVED" : "REJECTED");
    }
}
