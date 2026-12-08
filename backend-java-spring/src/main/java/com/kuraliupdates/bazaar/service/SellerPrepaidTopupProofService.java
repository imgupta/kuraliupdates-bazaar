package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerPrepaidTopupProofService {
    private static final int MAX_PROOF_BYTES = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String, Object> upload(String topupId, String sellerId, String fileName,
                                     String contentType, String contentBase64) {
        if (blank(fileName) || blank(contentType) || contentBase64 == null) {
            throw bad("Select a payment proof file");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(contentBase64);
        } catch (IllegalArgumentException ex) {
            throw bad("Invalid base64 file content");
        }
        if (bytes.length == 0 || bytes.length > MAX_PROOF_BYTES) {
            throw bad("Proof must be between 1 byte and 5 MiB");
        }
        String type = contentType.toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(type) || !signature(bytes, type)) {
            throw bad("Only valid PDF, JPEG or PNG proof files are accepted");
        }
        Integer owned = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=? AND SELLER_ID=? AND STATUS='PENDING'",
                Integer.class, topupId, sellerId);
        if (owned == null || owned == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Pending top-up not found");
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String id = "proof-" + UUID.randomUUID();
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_TOPUP_PROOFS
                (PROOF_ID,TOPUP_ID,SELLER_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,FILE_BYTES,UPLOADED_AT,UPLOADED_BY)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, id, topupId, sellerId, safeName(fileName), type, bytes.length, hash, bytes,
                    LocalDateTime.now(), sellerId);
            return Map.of("proofId", id, "sha256", hash, "size", bytes.length, "status", "UPLOADED");
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store payment proof");
        }
    }

    private static boolean signature(byte[] bytes, String type) {
        if ("application/pdf".equals(type)) {
            return bytes.length > 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D'
                    && bytes[3] == 'F' && bytes[4] == '-';
        }
        if ("image/png".equals(type)) {
            return bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 80 && bytes[2] == 78
                    && bytes[3] == 71 && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
        }
        return bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216
                && (bytes[2] & 255) == 255;
    }

    private static String safeName(String value) {
        String safe = value.replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.length() > 180 ? safe.substring(safe.length() - 180) : safe;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
