package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerApplicationCommandService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Transactional
    public Map<String, Object> createOrResumeSelf(UserEntity user, Map<String, Object> body) {
        Map<String, Object> details = new LinkedHashMap<>(body == null ? Map.of() : body);
        details.put("ownerName", text(details, "ownerName").isBlank() ? user.getName() : text(details, "ownerName"));
        details.put("email", user.getEmail());
        details.put("phone", user.getPhone());
        validate(details);
        List<Map<String, String>> existing = jdbc.query(
                "SELECT APPLICATION_ID,STATUS FROM SELLER_APPLICATIONS WHERE SELLER_USER_ID=?",
                (rs, row) -> Map.of("id", rs.getString(1), "status", rs.getString(2)), user.getUserId());
        String accessToken = UUID.randomUUID().toString() + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        String id;
        if (!existing.isEmpty()) {
            id = existing.get(0).get("id");
            if (!Set.of("DRAFT", "IN_PROGRESS", "ACTION_REQUIRED").contains(existing.get(0).get("status"))) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Your seller application has already been submitted and is read-only");
            }
            jdbc.update("UPDATE SELLER_APPLICATIONS SET OWNER_NAME=?,EMAIL=?,PHONE=?,SHOP_NAME=?,APPLICATION_JSON=?,STATUS='IN_PROGRESS',ACCESS_TOKEN_HASH=?,ACCESS_TOKEN_EXPIRES_AT=?,UPDATED_AT=? WHERE APPLICATION_ID=?",
                    text(details, "ownerName"), text(details, "email").toLowerCase(Locale.ROOT),
                    text(details, "phone").replaceAll("\\D", ""), text(details, "shopName"), json(details),
                    hash(accessToken), now.plusDays(30), now, id);
            audit(id, user.getUserId(), "SELLER_APPLICATION_RESUMED",
                    "Seller resumed the shared application");
        } else {
            id = "sapp-" + UUID.randomUUID();
            jdbc.update("INSERT INTO SELLER_APPLICATIONS (APPLICATION_ID,SELLER_USER_ID,OWNER_NAME,EMAIL,PHONE,SHOP_NAME,STATUS,APPLICATION_JSON,ACCESS_TOKEN_HASH,ACCESS_TOKEN_EXPIRES_AT,CREATED_BY,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,'IN_PROGRESS',?,?,?,?,?,?)",
                    id, user.getUserId(), text(details, "ownerName"), text(details, "email").toLowerCase(Locale.ROOT),
                    text(details, "phone").replaceAll("\\D", ""), text(details, "shopName"), json(details),
                    hash(accessToken), now.plusDays(30), user.getUserId(), now, now);
            audit(id, user.getUserId(), "APPLICATION_CREATED",
                    "Seller created shared application after contact verification");
        }
        return Map.of("applicationId", id, "status", "IN_PROGRESS", "sellerAccessToken", accessToken);
    }

    private void validate(Map<String, Object> body) {
        for (String key : List.of("ownerName", "email", "phone", "shopName")) {
            if (text(body, key).isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, key + " is required");
        }
        if (text(body, "ownerName").length() > 150 || text(body, "shopName").length() > 150
                || text(body, "email").length() > 254
                || text(body, "phone").replaceAll("\\D", "").length() != 10) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Check owner, shop, email and 10-digit mobile details");
        }
        if (!text(body, "email").matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid email address");
        }
    }

    private String json(Map<String, Object> value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid application details");
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void audit(String id, String actor, String action, String details) {
        jdbc.update("INSERT INTO SELLER_APPLICATION_AUDIT (AUDIT_ID,APPLICATION_ID,ACTOR,ACTION,DETAILS,CREATED_AT) VALUES (?,?,?,?,?,?)",
                "saud-" + UUID.randomUUID(), id, actor, action, details, LocalDateTime.now());
    }

    private static String text(Map<String, Object> map, String key) {
        return java.util.Objects.toString(map.get(key), "").trim();
    }
}
