package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerDocumentEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerDocumentRepository;
import com.kuraliupdates.bazaar.service.MalwareScanner;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SellerDocumentService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of("GST_CERTIFICATE", "FSSAI_CERTIFICATE",
            "SHOP_FRONT_PHOTO", "SHOP_INTERIOR_PHOTO", "TRADE_LICENSE", "UDYAM_CERTIFICATE");
    private static final Set<String> MIMES = Set.of("application/pdf", "image/jpeg", "image/png");

    private final SellerDocumentRepository docs;
    private final MalwareScanner malwareScanner;
    private final JdbcTemplate jdbc;

    public Map<String,Object> upload(String sellerId, String documentType, String originalFilename,
                                     String contentType, byte[] bytes) {
        String type = documentType.trim().toUpperCase(Locale.ROOT);
        String mime = Optional.ofNullable(contentType).orElse("").toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported document type");
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw new ApiException(HttpStatus.BAD_REQUEST, "File must be between 1 byte and 5 MB");
        if (!MIMES.contains(mime))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PDF, JPEG and PNG files are accepted");
        if (!signature(mime, bytes))
            throw new ApiException(HttpStatus.BAD_REQUEST, "File signature does not match its content type");

        String name = Optional.ofNullable(originalFilename).orElse("document")
                .replaceAll("[^A-Za-z0-9._-]", "_");
        SellerDocumentEntity document = docs.save(SellerDocumentEntity.builder()
                .documentId("sdoc-" + UUID.randomUUID()).sellerId(sellerId)
                .documentType(type).fileName(name).contentType(mime).fileSize((long) bytes.length)
                .documentData(bytes).verificationStatus("PENDING").scanStatus("QUARANTINED")
                .scanResult("Awaiting malware scan").uploadedAt(LocalDateTime.now()).build());

        boolean scanEnabled = configEnabled("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED", true);
        boolean clean = scanEnabled ? scanAndPersist(document) : markNotScanned(document);
        Map<String,Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("documentId", document.getDocumentId());
        response.put("verificationStatus", document.getVerificationStatus());
        response.put("scanStatus", document.getScanStatus());
        response.put("message", clean ? "Document passed malware scanning and is awaiting admin review"
                : "Document is quarantined and unavailable until a malware scan succeeds");
        response.put("httpStatus", clean ? HttpStatus.CREATED.value() : HttpStatus.ACCEPTED.value());
        return response;
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> metadata(String sellerId) {
        return docs.findBySellerIdOrderByUploadedAtDesc(sellerId).stream().map(document -> {
            Map<String,Object> map = new LinkedHashMap<>();
            map.put("documentId", document.getDocumentId());
            map.put("documentType", document.getDocumentType());
            map.put("fileName", document.getFileName());
            map.put("contentType", document.getContentType());
            map.put("fileSize", document.getFileSize());
            map.put("verificationStatus", document.getVerificationStatus());
            map.put("scanStatus", document.getScanStatus());
            map.put("scanResult", document.getScanResult());
            map.put("scannedAt", document.getScannedAt());
            map.put("uploadedAt", document.getUploadedAt());
            map.put("verifiedAt", document.getVerifiedAt());
            map.put("rejectionReason", document.getRejectionReason());
            return map;
        }).toList();
    }

    @Transactional(readOnly = true)
    public SellerDocumentEntity findDocument(String sellerId, String documentId) {
        return docs.findByDocumentIdAndSellerId(documentId, sellerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document not found"));
    }

    public Map<String,Object> rescan(String sellerId, String documentId) {
        SellerDocumentEntity document = findDocument(sellerId, documentId);
        if ("CLEAN".equals(document.getScanStatus()))
            return Map.of("success", true, "scanStatus", "CLEAN", "message", "Document already passed scanning");
        boolean clean = scanAndPersist(document);
        return Map.of("success", clean, "scanStatus", document.getScanStatus(),
                "message", clean ? "Document passed malware scanning" :
                        "Document remains quarantined; scanner did not return a clean result");
    }

    public Map<String,Object> verify(String sellerId, String documentId, String status, String reason, String actor) {
        SellerDocumentEntity document = findDocument(sellerId, documentId);
        requireClean(document);
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("VERIFIED", "REJECTED").contains(normalized))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Status must be VERIFIED or REJECTED");
        String normalizedReason = reason == null ? "" : reason.trim();
        if ("REJECTED".equals(normalized)
                && (normalizedReason.isBlank() || normalizedReason.length() > 1000))
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "A rejection reason between 1 and 1000 characters is required");
        document.setVerificationStatus(normalized);
        document.setVerifiedBy(actor);
        document.setVerifiedAt(LocalDateTime.now());
        document.setRejectionReason("REJECTED".equals(normalized) ? normalizedReason : null);
        docs.save(document);
        return Map.of("success", true, "verificationStatus", normalized);
    }

    public void requireClean(SellerDocumentEntity document) {
        if (!"CLEAN".equals(document.getScanStatus())
                && !(!configEnabled("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED", true)
                && "NOT_SCANNED".equals(document.getScanStatus())))
            throw new ApiException(HttpStatus.LOCKED, "Document is quarantined until malware scanning succeeds");
    }

    private boolean markNotScanned(SellerDocumentEntity document) {
        document.setScanStatus("NOT_SCANNED");
        document.setScanResult("Malware scanning disabled by administrator");
        document.setScannedAt(null);
        document.setScannerVersion(null);
        docs.save(document);
        return true;
    }

    private boolean configEnabled(String key, boolean fallback) {
        try {
            String value = jdbc.queryForObject(
                    "SELECT CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY=?",
                    String.class, key);
            return value == null ? fallback : "true".equalsIgnoreCase(value);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            return fallback;
        }
    }

    private boolean scanAndPersist(SellerDocumentEntity document) {
        document.setScanStatus("QUARANTINED");
        document.setScanResult("Scan in progress");
        docs.save(document);
        try {
            MalwareScanner.ScanResult result = malwareScanner.scan(document.getDocumentData());
            document.setScanStatus(result == MalwareScanner.ScanResult.CLEAN ? "CLEAN" : "INFECTED");
            document.setScanResult(result == MalwareScanner.ScanResult.CLEAN
                    ? "ClamAV reported clean" : "ClamAV detected malware");
            document.setScannedAt(LocalDateTime.now());
            document.setScannerVersion("ClamAV clamd INSTREAM");
            docs.save(document);
            return result == MalwareScanner.ScanResult.CLEAN;
        } catch (RuntimeException exception) {
            document.setScanStatus("SCAN_FAILED");
            document.setScanResult("Scanner unavailable, timed out, or returned an indeterminate result");
            document.setScannedAt(null);
            document.setScannerVersion(null);
            docs.save(document);
            return false;
        }
    }

    private boolean signature(String mime, byte[] bytes) {
        if (bytes.length < 4) return false;
        if ("application/pdf".equals(mime))
            return bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
        if ("image/png".equals(mime))
            return bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 80
                    && bytes[2] == 78 && bytes[3] == 71;
        return (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255;
    }
}
