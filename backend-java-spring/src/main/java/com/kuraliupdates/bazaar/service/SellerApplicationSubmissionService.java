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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerApplicationSubmissionService {
    private final JdbcTemplate jdbc;
    private final SellerApplicationReadService applicationReadService;
    private final SellerOnboardingLeadService sellerLeads;

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> submit(String id, String actor, boolean sellerAccepted, String token) {
        if (sellerAccepted) applicationReadService.read(id, true, token);
        List<String> lockedStatuses = jdbc.queryForList(
                "SELECT STATUS FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=? FOR UPDATE",
                String.class, id);
        if (lockedStatuses.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
        Map<String, Object> app = applicationReadService.read(id, sellerAccepted, token);
        if (!"IN_PROGRESS".equals(lockedStatuses.get(0)) && !"DRAFT".equals(lockedStatuses.get(0))) {
            throw new ApiException(HttpStatus.CONFLICT, "Application is not ready to submit");
        }
        Map<String, Object> details = (Map<String, Object>) app.get("details");
        validate(details);
        if (!sellerAccepted && !Boolean.TRUE.equals(details.get("agreementAccepted"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Seller must personally accept the seller agreement before submission");
        }
        List<Map<String, Object>> docs = jdbc.queryForList(
                "SELECT DOCUMENT_ID,DOCUMENT_TYPE,FILE_NAME,FILE_SIZE,SCAN_STATUS,VERIFICATION_STATUS,REJECTION_REASON,UPLOADED_AT FROM SELLER_APPLICATION_DOCUMENTS WHERE APPLICATION_ID=? ORDER BY UPLOADED_AT DESC",
                id);
        requireCleanDocument(docs, "SHOP_FRONT_PHOTO");
        if (!text(details, "gstNumber").isBlank()) requireCleanDocument(docs, "GST_CERTIFICATE");
        if (!text(details, "fssaiNumber").isBlank()) requireCleanDocument(docs, "FSSAI_CERTIFICATE");
        String leadId = text(details, "leadId");
        if (sellerAccepted && leadId.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "A verified seller registration lead must be linked before submission");
        }
        int changed = jdbc.update("UPDATE SELLER_APPLICATIONS SET STATUS='SUBMITTED',UPDATED_AT=? WHERE APPLICATION_ID=? AND STATUS IN ('DRAFT','IN_PROGRESS')",
                LocalDateTime.now(), id);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Application state changed; reload before submitting");
        if (!leadId.isBlank()) {
            sellerLeads.markApplicationSubmitted(leadId, text(details, "email").toLowerCase(Locale.ROOT),
                    text(details, "phone").replaceAll("\\D", ""), id);
        }
        jdbc.update("INSERT INTO SELLER_APPLICATION_AUDIT (AUDIT_ID,APPLICATION_ID,ACTOR,ACTION,DETAILS,CREATED_AT) VALUES (?,?,?,?,?,?)",
                "saud-" + UUID.randomUUID(), id, actor, "APPLICATION_SUBMITTED",
                "Submitted for admin review", LocalDateTime.now());
        return Map.of("applicationId", id, "status", "SUBMITTED");
    }

    private void requireCleanDocument(List<Map<String, Object>> docs, String type) {
        Map<String, Object> latest = docs.stream()
                .filter(document -> type.equals(document.get("DOCUMENT_TYPE")))
                .findFirst().orElse(null);
        if (latest == null || !("CLEAN".equals(latest.get("SCAN_STATUS"))
                || (!configEnabled("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED", true)
                && "NOT_SCANNED".equals(latest.get("SCAN_STATUS"))))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A clean " + type + " document is required before submission");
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

    private static String text(Map<String, Object> map, String key) {
        return Objects.toString(map.get(key), "").trim();
    }
}
