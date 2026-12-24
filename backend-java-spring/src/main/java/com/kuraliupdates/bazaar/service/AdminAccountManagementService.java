package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminAccountManagementService {
    private static final Set<String> ROOT_ADMIN_EMAILS = Set.of(
            "shubham.gupta180296@gmail.com", "sg7508359237@gmail.com", "admin@kuraliupdates.com");

    private final UserRepository userRepository;
    private final SellerRepository sellerRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final DailyHelpProfessionalRepository dailyHelpProfessionalRepository;
    private final JdbcTemplate jdbcTemplate;

    public record OperationResult<T>(int status, T body) {}

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAccountDirectory(String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> result = new ArrayList<>();
        for (var user : userRepository.findAllByOrderByCreatedAtDesc()) {
            List<String> roles = new ArrayList<>();
            roles.add("BUYER");
            if (sellerRepository.findByEmailIgnoreCase(user.getEmail()).isPresent()) roles.add("SELLER");
            if (deliveryAgentRepository.findByEmail(user.getEmail()).isPresent()) roles.add("DELIVERY");
            if (dailyHelpProfessionalRepository.findByPhone(user.getPhone()).isPresent()) roles.add("DAILY_HELP");
            if ("ADMIN".equalsIgnoreCase(user.getRole()) || Integer.valueOf(1).equals(user.getIsAdmin())) roles.add("ADMIN");
            String haystack = String.join(" ", String.valueOf(user.getUserId()), String.valueOf(user.getName()),
                    String.valueOf(user.getEmail()), String.valueOf(user.getPhone()), String.join(" ", roles)).toLowerCase(Locale.ROOT);
            if (!term.isEmpty() && !haystack.contains(term)) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", user.getUserId());
            row.put("name", user.getName());
            row.put("email", user.getEmail());
            row.put("phone", user.getPhone());
            row.put("locality", user.getLocality());
            row.put("roles", roles);
            row.put("accountStatus", user.getAccountStatus() == null ? "ACTIVE" : user.getAccountStatus());
            row.put("statusReason", user.getAccountStatusReason());
            row.put("statusUpdatedAt", user.getAccountStatusUpdatedAt());
            row.put("createdAt", user.getCreatedAt());
            row.put("lastLogin", user.getLastLogin());
            result.add(row);
        }
        return result;
    }

    @Transactional
    public OperationResult<Map<String, Object>> updateBuyerDetails(
            String userId, Map<String, String> request, UserEntity actor) {
        var target = userRepository.findById(userId).orElse(null);
        if (target == null || !"BUYER".equalsIgnoreCase(target.getRole())) return new OperationResult<>(404, null);
        if (actor == null || !Integer.valueOf(1).equals(actor.getIsAdmin())) {
            return result(403, "Root administrator access is required.");
        }
        String name = request.getOrDefault("name", "").trim();
        String email = request.getOrDefault("email", "").trim().toLowerCase(Locale.ROOT);
        String phone = asciiDigitsOnly(request.getOrDefault("phone", ""));
        String locality = request.getOrDefault("locality", "").trim();
        String address = request.getOrDefault("address", "").trim();
        String formattedAddress = request.getOrDefault("formattedAddress", "").trim();
        if (name.isBlank() || name.length() > 150) return result(400, "Name is required and must be at most 150 characters.");
        if (!validEmail(email)) return result(400, "Enter a valid email address.");
        if (!isTenAsciiDigits(phone)) return result(400, "Enter a valid 10-digit mobile number.");
        if (locality.length() > 150 || address.length() > 500 || formattedAddress.length() > 500)
            return result(400, "Address details exceed the allowed length.");
        var emailOwner = userRepository.findByEmail(email).orElse(null);
        if (emailOwner != null && !emailOwner.getUserId().equals(userId))
            return result(409, "This email address is already used by another account.");
        var phoneOwner = userRepository.findByPhone(phone).orElse(null);
        if (phoneOwner != null && !phoneOwner.getUserId().equals(userId))
            return result(409, "This mobile number is already used by another account.");
        String previousStatus = target.getAccountStatus() == null ? "ACTIVE" : target.getAccountStatus();
        List<String> changed = new ArrayList<>();
        if (!java.util.Objects.equals(target.getName(), name)) { target.setName(name); changed.add("name"); }
        if (!java.util.Objects.equals(target.getEmail(), email)) { target.setEmail(email); changed.add("email"); }
        if (!java.util.Objects.equals(target.getPhone(), phone)) { target.setPhone(phone); changed.add("phone"); }
        if (!java.util.Objects.equals(target.getLocality(), locality)) { target.setLocality(locality); changed.add("locality"); }
        if (!java.util.Objects.equals(target.getAddress(), address)) { target.setAddress(address); changed.add("address"); }
        if (!java.util.Objects.equals(target.getFormattedAddress(), formattedAddress)) { target.setFormattedAddress(formattedAddress); changed.add("formattedAddress"); }
        userRepository.save(target);
        if (!changed.isEmpty()) {
            jdbcTemplate.update("""
                    INSERT INTO ADMIN_ACCOUNT_AUDIT
                      (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
                       ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                    target.getUserId(), target.getEmail(), "BUYER_PROFILE_UPDATE", previousStatus,
                    previousStatus, "Updated fields: " + String.join(", ", changed), LocalDateTime.now());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", target.getUserId()); body.put("name", target.getName());
        body.put("email", target.getEmail()); body.put("phone", target.getPhone());
        body.put("locality", target.getLocality()); body.put("address", target.getAddress());
        body.put("formattedAddress", target.getFormattedAddress());
        return new OperationResult<>(200, body);
    }

    @Transactional
    public OperationResult<Map<String, Object>> updateAccountStatus(
            String userId, Map<String, String> request, UserEntity actor) {
        var target = userRepository.findById(userId).orElse(null);
        if (target == null) return new OperationResult<>(404, null);
        if (actor == null) return result(403, "Authenticated admin identity is required.");
        if (actor.getUserId().equals(target.getUserId()))
            return result(400, "You cannot suspend, revoke, or modify your own admin account.");
        if (target.getEmail() != null && ROOT_ADMIN_EMAILS.contains(target.getEmail().trim().toLowerCase(Locale.ROOT)))
            return result(400, "Root administrator accounts are protected from account-status changes.");
        String newStatus = request.getOrDefault("status", "").trim().toUpperCase(Locale.ROOT);
        String reason = request.getOrDefault("reason", "").trim();
        if (!Set.of("ACTIVE", "SUSPENDED", "REVOKED").contains(newStatus))
            return result(400, "Status must be ACTIVE, SUSPENDED, or REVOKED.");
        if (!"ACTIVE".equals(newStatus) && reason.isBlank())
            return result(400, "A reason is required for suspension or revocation.");
        String previous = target.getAccountStatus() == null ? "ACTIVE" : target.getAccountStatus().toUpperCase(Locale.ROOT);
        target.setAccountStatus(newStatus);
        target.setAccountStatusReason(reason.isBlank() ? null : reason);
        target.setAccountStatusUpdatedAt(LocalDateTime.now());
        target.setAccountSuspendedUntil(null);
        userRepository.save(target);
        if (!"ACTIVE".equals(newStatus)) jdbcTemplate.update("DELETE FROM USER_SESSIONS WHERE USER_ID = ?", target.getUserId());
        jdbcTemplate.update("""
                INSERT INTO ADMIN_ACCOUNT_AUDIT
                  (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
                   ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                target.getUserId(), target.getEmail(), "ACCOUNT_STATUS", previous, newStatus,
                reason.isBlank() ? null : reason, LocalDateTime.now());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", target.getUserId());
        body.put("accountStatus", newStatus);
        body.put("statusReason", target.getAccountStatusReason());
        body.put("statusUpdatedAt", target.getAccountStatusUpdatedAt());
        body.put("sessionsRevoked", !"ACTIVE".equals(newStatus));
        return new OperationResult<>(200, body);
    }

    @Transactional
    public OperationResult<Map<String, Object>> revokeAccountSessions(String userId, UserEntity actor) {
        var target = userRepository.findById(userId).orElse(null);
        if (target == null) return new OperationResult<>(404, null);
        if (actor == null) return result(403, "Authenticated admin identity is required.");
        if (actor.getUserId().equals(target.getUserId()))
            return result(400, "You cannot revoke your own admin session.");
        int deleted = jdbcTemplate.update("DELETE FROM USER_SESSIONS WHERE USER_ID = ?", target.getUserId());
        jdbcTemplate.update("""
                INSERT INTO ADMIN_ACCOUNT_AUDIT
                  (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
                   ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                target.getUserId(), target.getEmail(), "REVOKE_SESSIONS",
                target.getAccountStatus(), target.getAccountStatus(), "Admin revoked active sessions", LocalDateTime.now());
        return new OperationResult<>(200, Map.of("userId", userId, "sessionsRevoked", deleted));
    }

    @Transactional(readOnly = true)
    public OperationResult<List<Map<String, Object>>> getAccountAudit(String userId) {
        if (!userRepository.existsById(userId)) return new OperationResult<>(404, null);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT AUDIT_ID AS "auditId", ACTOR_USER_ID AS "actorUserId",
                       ACTOR_EMAIL AS "actorEmail", TARGET_USER_ID AS "targetUserId",
                       TARGET_EMAIL AS "targetEmail", ACTION AS "action",
                       PREVIOUS_STATUS AS "previousStatus", NEW_STATUS AS "newStatus",
                       REASON AS "reason", OCCURRED_AT AS "occurredAt"
                  FROM ADMIN_ACCOUNT_AUDIT WHERE TARGET_USER_ID = ?
                 ORDER BY OCCURRED_AT DESC
                """, userId);
        return new OperationResult<>(200, rows);
    }

    private static OperationResult<Map<String, Object>> result(int status, String message) {
        return new OperationResult<>(status, Map.of("message", message));
    }


    private static String asciiDigitsOnly(String value) {
        StringBuilder digits = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current >= '0' && current <= '9') digits.append(current);
        }
        return digits.toString();
    }

    private static boolean isTenAsciiDigits(String value) {
        if (value.length() != 10) return false;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current < '0' || current > '9') return false;
        }
        return true;
    }

    private static boolean validEmail(String email) {
        if (email == null || email.isBlank() || email.length() > 254) return false;
        int at = email.indexOf('@');
        return at > 0 && at == email.lastIndexOf('@') && at < email.length() - 3
                && email.indexOf('.', at + 2) > at + 1
                && email.charAt(email.length() - 1) != '.'
                && email.chars().noneMatch(Character::isWhitespace);
    }

}
