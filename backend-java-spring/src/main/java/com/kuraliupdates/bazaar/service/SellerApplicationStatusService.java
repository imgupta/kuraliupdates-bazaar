package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerApplicationStatusService {
    private final JdbcTemplate jdbc;
    private final SellerApplicationReadService applicationReadService;

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> changeStatus(String id, String statusValue, String reasonValue, String actor) {
        String next = statusValue == null ? "" : statusValue.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("UNDER_REVIEW", "ACTION_REQUIRED", "APPROVED", "REJECTED").contains(next)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported application status");
        }
        String reason = reasonValue == null ? null : reasonValue.trim();
        if (("ACTION_REQUIRED".equals(next) || "REJECTED".equals(next))
                && (reason == null || reason.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A reason is required for this status");
        }
        if (reason != null && reason.length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Status reason must be 1000 characters or fewer");
        }
        List<String> lockedStatuses = jdbc.queryForList(
                "SELECT STATUS FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=? FOR UPDATE",
                String.class, id);
        if (lockedStatuses.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
        Map<String, Object> current = applicationReadService.read(id, false, null);
        String currentStatus = lockedStatuses.get(0);
        Map<String, Set<String>> transitions = Map.of(
                "SUBMITTED", Set.of("UNDER_REVIEW", "ACTION_REQUIRED", "REJECTED"),
                "UNDER_REVIEW", Set.of("ACTION_REQUIRED", "APPROVED", "REJECTED"),
                "ACTION_REQUIRED", Set.of("UNDER_REVIEW", "REJECTED"),
                "APPROVED", Set.of(),
                "REJECTED", Set.of("ACTION_REQUIRED"));
        if (!transitions.getOrDefault(currentStatus, Set.of()).contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Invalid application status transition from " + currentStatus + " to " + next);
        }
        if ("APPROVED".equals(next)) {
            Map<String, Object> details = (Map<String, Object>) current.get("details");
            List<Map<String, Object>> docs = jdbc.queryForList(
                    "SELECT DOCUMENT_ID,DOCUMENT_TYPE,FILE_NAME,FILE_SIZE,SCAN_STATUS,VERIFICATION_STATUS,REJECTION_REASON,UPLOADED_AT FROM SELLER_APPLICATION_DOCUMENTS WHERE APPLICATION_ID=? ORDER BY UPLOADED_AT DESC",
                    id);
            requireVerifiedDocument(docs, "SHOP_FRONT_PHOTO");
            if (!text(details, "gstNumber").isBlank()) requireVerifiedDocument(docs, "GST_CERTIFICATE");
            if (!text(details, "fssaiNumber").isBlank()) requireVerifiedDocument(docs, "FSSAI_CERTIFICATE");
        }
        int changed = jdbc.update("UPDATE SELLER_APPLICATIONS SET STATUS=?,STATUS_REASON=?,UPDATED_AT=? WHERE APPLICATION_ID=? AND STATUS=?",
                next, reason, LocalDateTime.now(), id, currentStatus);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Application state changed; reload before updating status");
        if ("APPROVED".equals(next)) {
            jdbc.update("UPDATE SELLER_ONBOARDING_LEADS SET STATUS='CONVERTED',UPDATED_AT=? WHERE APPLICATION_ID=? AND STATUS='APPLICATION_SUBMITTED'",
                    LocalDateTime.now(), id);
        }
        jdbc.update("INSERT INTO SELLER_APPLICATION_AUDIT (AUDIT_ID,APPLICATION_ID,ACTOR,ACTION,DETAILS,CREATED_AT) VALUES (?,?,?,?,?,?)",
                "saud-" + UUID.randomUUID(), id, actor, "STATUS_" + next, reason, LocalDateTime.now());
        return applicationReadService.read(id, false, null);
    }

    private void requireVerifiedDocument(List<Map<String, Object>> docs, String type) {
        Map<String, Object> latest = docs.stream()
                .filter(document -> type.equals(document.get("DOCUMENT_TYPE")))
                .findFirst().orElse(null);
        if (latest == null || !("CLEAN".equals(latest.get("SCAN_STATUS"))
                || (!configEnabled("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED", true)
                && "NOT_SCANNED".equals(latest.get("SCAN_STATUS"))))
                || !"VERIFIED".equals(latest.get("VERIFICATION_STATUS"))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The latest " + type + " document must be clean and admin-verified before approval");
        }
    }

    private boolean configEnabled(String key, boolean fallback) {
        try {
            return "true".equalsIgnoreCase(Objects.toString(
                    jdbc.queryForObject("SELECT CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY=?",
                            String.class, key), Boolean.toString(fallback)));
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            return fallback;
        }
    }

    private static String text(Map<String, Object> map, String key) {
        return Objects.toString(map.get(key), "").trim();
    }
}
