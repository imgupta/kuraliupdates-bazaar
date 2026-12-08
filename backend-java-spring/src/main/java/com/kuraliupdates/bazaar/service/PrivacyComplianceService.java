package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

/** Owns privacy-request and compliance persistence while controllers retain authentication checks. */
@Service
@RequiredArgsConstructor
public class PrivacyComplianceService {
    private static final Set<String> REQUEST_TYPES = Set.of("ACCESS", "CORRECTION", "ERASURE", "WITHDRAW_CONSENT", "GRIEVANCE");
    private static final Set<String> REQUEST_STATUSES = Set.of("OPEN", "IN_REVIEW", "COMPLETED", "REJECTED");
    private static final Set<String> ALLOWED_CONFIG = Set.of(
        "SELLER_GST_REQUIRED", "SELLER_FSSAI_REQUIRED_CATEGORIES", "SELLER_GST_REQUIRED_CATEGORIES",
        "MINIMUM_REGISTRATION_AGE", "ALLOW_MINOR_REGISTRATION", "PRIVACY_NOTICE_VERSION",
        "PRIVACY_CONTACT_EMAIL", "GRIEVANCE_CONTACT_EMAIL", "SELLER_BILL_MALWARE_SCAN_ENABLED",
        "SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED");
    private static final Set<String> BOOLEAN_CONFIG = Set.of(
        "SELLER_GST_REQUIRED", "ALLOW_MINOR_REGISTRATION", "SELLER_BILL_MALWARE_SCAN_ENABLED",
        "SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED");

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> noticeMetadata() {
        Map<String, String> config = readConfig();
        return Map.of("version", config.getOrDefault("PRIVACY_NOTICE_VERSION", "2026-11-16-v1"),
            "privacyContact", config.getOrDefault("PRIVACY_CONTACT_EMAIL", "NOT_CONFIGURED"),
            "grievanceContact", config.getOrDefault("GRIEVANCE_CONTACT_EMAIL", "NOT_CONFIGURED"),
            "publicationStatus", "DRAFT_CONTACTS_REQUIRE_CONFIGURATION");
    }

    @Transactional
    public Map<String, Object> acknowledge(String userId, Map<String, String> body) {
        String version = required(body.get("version"), "Privacy notice version is required");
        String language = Optional.ofNullable(body.get("language")).orElse("en").trim().toLowerCase(Locale.ROOT);
        if (!Set.of("en", "hi", "pa").contains(language)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported notice language");
        }
        jdbc.update("MERGE INTO KU_PRIVACY_NOTICE_ACKS t USING (SELECT ? USER_ID, ? NOTICE_VERSION, ? LANGUAGE_CODE FROM dual) s ON (t.USER_ID=s.USER_ID AND t.NOTICE_VERSION=s.NOTICE_VERSION AND t.LANGUAGE_CODE=s.LANGUAGE_CODE) WHEN NOT MATCHED THEN INSERT (ACK_ID,USER_ID,NOTICE_VERSION,LANGUAGE_CODE,ACKNOWLEDGED_AT) VALUES (?,s.USER_ID,s.NOTICE_VERSION,s.LANGUAGE_CODE,?)",
            userId, version, language, UUID.randomUUID().toString(), Timestamp.valueOf(LocalDateTime.now()));
        audit(userId, "PRIVACY_NOTICE_ACKNOWLEDGED", "USER", userId, "version=" + version + ";language=" + language);
        return Map.of("success", true, "version", version, "acknowledged", true);
    }

    @Transactional
    public Map<String, Object> createRequest(String userId, Map<String, String> body) {
        String type = required(body.get("type"), "Request type is required").toUpperCase(Locale.ROOT);
        if (!REQUEST_TYPES.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported privacy request type");
        }
        String details = Optional.ofNullable(body.get("details")).orElse("").trim();
        if (details.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Details must be 2000 characters or fewer");
        }
        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO KU_PRIVACY_REQUESTS (REQUEST_ID,USER_ID,REQUEST_TYPE,DETAILS,STATUS,REQUESTED_AT,DUE_AT) VALUES (?,?,?,?,?,?,?)",
            id, userId, type, details, "OPEN", Timestamp.valueOf(now), Timestamp.valueOf(now.plusDays(30)));
        audit(userId, "PRIVACY_REQUEST_CREATED", "PRIVACY_REQUEST", id, "type=" + type);
        return Map.of("success", true, "requestId", id, "status", "OPEN", "requestedAt", now.toString());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> mine(String userId) {
        return jdbc.query("SELECT REQUEST_ID,REQUEST_TYPE,STATUS,REQUESTED_AT,DUE_AT,RESOLVED_AT,RESOLUTION_NOTE FROM KU_PRIVACY_REQUESTS WHERE USER_ID=? ORDER BY REQUESTED_AT DESC",
            (rs, n) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("requestId", rs.getString("REQUEST_ID"));
                row.put("type", rs.getString("REQUEST_TYPE"));
                row.put("status", rs.getString("STATUS"));
                row.put("requestedAt", rs.getTimestamp("REQUESTED_AT"));
                row.put("dueAt", rs.getTimestamp("DUE_AT"));
                row.put("resolvedAt", rs.getTimestamp("RESOLVED_AT"));
                row.put("resolutionNote", rs.getString("RESOLUTION_NOTE"));
                return row;
            }, userId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> queue(String status) {
        String normalized = status.toUpperCase(Locale.ROOT);
        if (!REQUEST_STATUSES.contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported status");
        }
        return jdbc.query("SELECT REQUEST_ID,USER_ID,REQUEST_TYPE,DETAILS,STATUS,REQUESTED_AT,DUE_AT FROM KU_PRIVACY_REQUESTS WHERE STATUS=? ORDER BY REQUESTED_AT",
            (rs, n) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("requestId", rs.getString("REQUEST_ID"));
                row.put("userId", rs.getString("USER_ID"));
                row.put("type", rs.getString("REQUEST_TYPE"));
                row.put("details", rs.getString("DETAILS"));
                row.put("status", rs.getString("STATUS"));
                row.put("requestedAt", rs.getTimestamp("REQUESTED_AT"));
                row.put("dueAt", rs.getTimestamp("DUE_AT"));
                return row;
            }, normalized);
    }

    @Transactional
    public Map<String, Object> update(String id, Map<String, String> body, String adminId) {
        String status = required(body.get("status"), "Status is required").toUpperCase(Locale.ROOT);
        if (!REQUEST_STATUSES.contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported status");
        }
        String note = Optional.ofNullable(body.get("resolutionNote")).orElse("").trim();
        if (("COMPLETED".equals(status) || "REJECTED".equals(status)) && note.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A resolution note and evidence reference are required before closing a request");
        }
        if (note.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resolution note too long");
        }
        int count = jdbc.update("UPDATE KU_PRIVACY_REQUESTS SET STATUS=?,RESOLUTION_NOTE=?,RESOLVED_AT=? WHERE REQUEST_ID=?",
            status, note, ("COMPLETED".equals(status) || "REJECTED".equals(status))
                ? Timestamp.valueOf(LocalDateTime.now()) : null, id);
        if (count == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Privacy request not found");
        }
        audit(adminId, "PRIVACY_REQUEST_UPDATED", "PRIVACY_REQUEST", id, "status=" + status);
        return Map.of("success", true, "requestId", id, "status", status);
    }

    @Transactional(readOnly = true)
    public Map<String, String> config() {
        return readConfig();
    }

    @Transactional
    public Map<String, Object> configure(Map<String, String> values, String adminId) {
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = entry.getKey();
            if (!ALLOWED_CONFIG.contains(key)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported compliance setting: " + key);
            }
            String value = required(entry.getValue(), "Configuration values cannot be blank");
            if (value.length() > 2000) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Configuration value too long");
            }
            if ("ALLOW_MINOR_REGISTRATION".equals(key) && "true".equalsIgnoreCase(value)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Minor registration is disabled until verifiable parental consent and child-data safeguards are implemented");
            }
            if (BOOLEAN_CONFIG.contains(key) && !Set.of("true", "false").contains(value.toLowerCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be true or false");
            }
            if ("MINIMUM_REGISTRATION_AGE".equals(key)) {
                try {
                    int age = Integer.parseInt(value);
                    if (age < 18 || age > 100) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum age must be between 18 and 100");
                }
            }
            jdbc.update("UPDATE KU_COMPLIANCE_CONFIG SET CONFIG_VALUE=?,UPDATED_BY=?,UPDATED_AT=? WHERE CONFIG_KEY=?",
                value, adminId, Timestamp.valueOf(LocalDateTime.now()), key);
        }
        audit(adminId, "COMPLIANCE_CONFIG_UPDATED", "PLATFORM", "GLOBAL", "keys=" + String.join(",", values.keySet()));
        return Map.of("success", true, "settings", readConfig());
    }

    private Map<String, String> readConfig() {
        Map<String, String> result = new LinkedHashMap<>();
        jdbc.query("SELECT CONFIG_KEY,CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG",
            (org.springframework.jdbc.core.RowCallbackHandler) rs -> result.put(rs.getString(1), rs.getString(2)));
        return result;
    }

    private void audit(String actor, String type, String subjectType, String subjectId, String metadata) {
        jdbc.update("INSERT INTO KU_SECURITY_AUDIT_EVENTS (EVENT_ID,ACTOR_USER_ID,EVENT_TYPE,SUBJECT_TYPE,SUBJECT_ID,CREATED_AT,METADATA) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), actor, type, subjectType, subjectId, Timestamp.valueOf(LocalDateTime.now()), metadata);
    }

    private String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }
}
