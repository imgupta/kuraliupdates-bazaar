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
    private final SellerApplicationReadService applicationReadService;

    @Transactional
    public Map<String, Object> createOrResumeSelf(UserEntity user, Map<String, Object> body) {
        jdbc.queryForList("SELECT USER_ID FROM USERS WHERE USER_ID=? FOR UPDATE", user.getUserId());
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

    @Transactional
    public Map<String, Object> createAdmin(Map<String, Object> body, String actor) {
        Map<String, Object> details = new LinkedHashMap<>(body == null ? Map.of() : body);
        details.remove("agreementAccepted");
        validate(details);
        String id = "sapp-" + UUID.randomUUID();
        String accessToken = UUID.randomUUID().toString() + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO SELLER_APPLICATIONS (APPLICATION_ID,OWNER_NAME,EMAIL,PHONE,SHOP_NAME,STATUS,APPLICATION_JSON,ACCESS_TOKEN_HASH,ACCESS_TOKEN_EXPIRES_AT,CREATED_BY,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,'DRAFT',?,?,?,?,?,?)",
                id, text(details, "ownerName"), text(details, "email").toLowerCase(Locale.ROOT),
                text(details, "phone").replaceAll("\\D", ""), text(details, "shopName"), json(details),
                hash(accessToken), now.plusDays(30), actor, now, now);
        audit(id, actor, "APPLICATION_CREATED", "CRM created application");
        return Map.of("applicationId", id, "status", "DRAFT", "sellerAccessToken", accessToken,
                "message", "Copy this secure continuation token now. It is not stored in readable form.");
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateAdmin(String id, Map<String, Object> body, String actor) {
        lockApplication(id);
        Map<String, Object> current = applicationReadService.read(id, false, null);
        Map<String, Object> original = (Map<String, Object>) current.get("details");
        Map<String, Object> merged = new LinkedHashMap<>(original);
        if (body != null) merged.putAll(body);
        merged.put("agreementAccepted", Boolean.FALSE);
        ensureVerifiedContactsUnchanged(original, merged);
        validate(merged);
        String next = "ACTION_REQUIRED".equals(current.get("status"))
                ? "IN_PROGRESS" : String.valueOf(current.get("status"));
        jdbc.update("UPDATE SELLER_APPLICATIONS SET OWNER_NAME=?,EMAIL=?,PHONE=?,SHOP_NAME=?,APPLICATION_JSON=?,STATUS=?,UPDATED_AT=? WHERE APPLICATION_ID=?",
                text(merged, "ownerName"), text(merged, "email").toLowerCase(Locale.ROOT),
                text(merged, "phone").replaceAll("\\D", ""), text(merged, "shopName"), json(merged),
                next, LocalDateTime.now(), id);
        audit(id, actor, "APPLICATION_UPDATED", "CRM updated application details");
        return applicationReadService.read(id, false, null);
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateApplicant(String id, String token, Map<String, Object> body) {
        applicationReadService.read(id, true, token);
        List<String> statuses = lockApplication(id);
        Map<String, Object> current = applicationReadService.read(id, true, token);
        if (!Set.of("DRAFT", "IN_PROGRESS", "ACTION_REQUIRED").contains(statuses.get(0))) {
            throw new ApiException(HttpStatus.CONFLICT, "This application is not currently editable");
        }
        Map<String, Object> original = (Map<String, Object>) current.get("details");
        Map<String, Object> merged = new LinkedHashMap<>(original);
        if (body != null) merged.putAll(body);
        ensureVerifiedContactsUnchanged(original, merged);
        validate(merged);
        int changed = jdbc.update("UPDATE SELLER_APPLICATIONS SET OWNER_NAME=?,EMAIL=?,PHONE=?,SHOP_NAME=?,APPLICATION_JSON=?,STATUS='IN_PROGRESS',UPDATED_AT=? WHERE APPLICATION_ID=? AND STATUS IN ('DRAFT','IN_PROGRESS','ACTION_REQUIRED')",
                text(merged, "ownerName"), text(merged, "email").toLowerCase(Locale.ROOT),
                text(merged, "phone").replaceAll("\\D", ""), text(merged, "shopName"),
                json(merged), LocalDateTime.now(), id);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Application state changed; reload before editing");
        audit(id, "SELLER", "SELLER_DETAILS_UPDATED", "Seller updated application details");
        return applicationReadService.read(id, true, token);
    }

    private List<String> lockApplication(String id) {
        List<String> statuses = jdbc.queryForList(
                "SELECT STATUS FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=? FOR UPDATE",
                String.class, id);
        if (statuses.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
        return statuses;
    }

    private void ensureVerifiedContactsUnchanged(Map<String, Object> original, Map<String, Object> updated) {
        if (original == null || text(original, "leadId").isBlank()) return;
        if (!text(original, "email").equalsIgnoreCase(text(updated, "email"))
                || !text(original, "phone").replaceAll("\\D", "")
                .equals(text(updated, "phone").replaceAll("\\D", ""))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Verified email and mobile cannot be changed on a linked application. Restart contact verification for updated details.");
        }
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
