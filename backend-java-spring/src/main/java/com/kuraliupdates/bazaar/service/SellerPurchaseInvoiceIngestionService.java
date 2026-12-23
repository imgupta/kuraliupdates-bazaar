package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerPurchaseInvoiceIngestionService {
    private static final long MAX_INVOICE_BYTES = 5L * 1024 * 1024;
    private static final java.util.Set<String> MIME_TYPES = java.util.Set.of("image/jpeg", "image/png", "application/pdf");
    private final JdbcTemplate jdbc;
    private final SellerInvoiceOcrService ocr;
    private final SellerInvoiceLineParser parser;
    private final MalwareScanner malwareScanner;
    private final SellerPurchaseInvoiceReadService invoiceReadService;

    @Transactional
    public Map<String, Object> upload(SellerEntity seller, String fileName, String contentType,
                                      long fileSize, byte[] bytes) {
        if (!"APPROVED".equalsIgnoreCase(seller.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your shop must be approved before adding inventory");
        }
        String mime = Optional.ofNullable(contentType).orElse("").toLowerCase(Locale.ROOT);
        if (fileSize <= 0 || fileSize > MAX_INVOICE_BYTES || bytes == null || bytes.length == 0
                || bytes.length > MAX_INVOICE_BYTES || !MIME_TYPES.contains(mime)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Upload a JPG, PNG or PDF purchase bill up to 5 MB");
        }
        if (!validSignature(mime, bytes)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The file content does not match its file type");
        }
        String malwareStatus = "NOT_SCANNED";
        LocalDateTime malwareScannedAt = null;
        if (configEnabled("SELLER_BILL_MALWARE_SCAN_ENABLED", true)) {
            try {
                if (malwareScanner.scan(bytes) != MalwareScanner.ScanResult.CLEAN) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "This purchase bill was blocked by the malware scanner");
                }
                malwareStatus = "CLEAN";
                malwareScannedAt = LocalDateTime.now();
            } catch (IllegalStateException unavailable) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Purchase bill upload is temporarily unavailable because malware scanning is not configured or reachable");
            }
        }
        List<String> sellerStatuses = jdbc.queryForList(
                "SELECT STATUS FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",
                String.class, seller.getSellerId());
        if (sellerStatuses.isEmpty() || !"APPROVED".equalsIgnoreCase(sellerStatuses.get(0))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your shop must be approved before adding inventory");
        }
        String hash = sha256(bytes);
        String invoiceId = "inv-" + UUID.randomUUID();
        String name = Optional.ofNullable(fileName).orElse("purchase-bill")
                .replaceAll("[^A-Za-z0-9._-]", "_");
        String extracted = "application/pdf".equals(mime) ? ocr.extractPdfText(bytes) : ocr.extractText(bytes);
        SellerInvoiceLineParser.ParseResult parsed = parser.parse(extracted);
        String ocrStatus = parsed.lines().isEmpty() ? "MANUAL_REVIEW" : "EXTRACTED";
        try {
            List<String> previousDrafts = jdbc.queryForList(
                    "SELECT INVOICE_ID FROM SELLER_PURCHASE_INVOICES WHERE SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW' FOR UPDATE",
                    String.class, seller.getSellerId());
            for (String previousId : previousDrafts) {
                jdbc.update("DELETE FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?", previousId);
                jdbc.update("DELETE FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",
                        previousId, seller.getSellerId());
            }
            jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICES (INVOICE_ID,SELLER_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,FILE_DATA,OCR_STATUS,OCR_TEXT,INVOICE_STATUS,CREATED_AT,UPDATED_AT,MALWARE_SCAN_STATUS,MALWARE_SCANNED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    invoiceId, seller.getSellerId(), name, mime, bytes.length, hash, bytes, ocrStatus, extracted,
                    "NEEDS_REVIEW", LocalDateTime.now(), LocalDateTime.now(), malwareStatus, malwareScannedAt);
        } catch (DuplicateKeyException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "This purchase bill was already uploaded");
        }
        if (extracted != null) insertDraftLines(invoiceId, extracted);
        Map<String, Object> response = invoiceReadService.invoice(invoiceId, seller.getSellerId());
        response.put("documentType", parsed.documentType());
        response.put("message", message(parsed));
        return response;
    }

    @Transactional
    public Map<String, Object> retryOcr(String invoiceId, String sellerId) {
        Map<String, Object> stored = jdbc.queryForMap(
                "SELECT CONTENT_TYPE,FILE_DATA,INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE",
                invoiceId, sellerId);
        if (!"NEEDS_REVIEW".equalsIgnoreCase(Objects.toString(stored.get("INVOICE_STATUS"), ""))) {
            throw new ApiException(HttpStatus.CONFLICT, "Only the current bill awaiting review can be re-read");
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?", Integer.class, invoiceId);
        if (count != null && count > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "OCR retry is available only before product lines are added");
        }
        byte[] bytes = (byte[]) stored.get("FILE_DATA");
        String mime = Objects.toString(stored.get("CONTENT_TYPE"), "");
        String extracted = "application/pdf".equalsIgnoreCase(mime) ? ocr.extractPdfText(bytes) : ocr.extractText(bytes);
        SellerInvoiceLineParser.ParseResult parsed = parser.parse(extracted);
        if (extracted == null || extracted.isBlank() || parsed.lines().isEmpty()) {
            String responseMessage = ocr.isConfigured()
                    ? "OCR provider returned no readable text. Check Google Cloud Vision API access, billing, permissions and image quality."
                    : "Invoice OCR is not configured. Set SELLER_INVOICE_VISION_API_KEY (or APP_SELLER_INVOICE_VISION_API_KEY) on the backend service.";
            jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET OCR_STATUS='MANUAL_REVIEW',OCR_TEXT=?,UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=?",
                    extracted, LocalDateTime.now(), invoiceId, sellerId);
            return Map.of("invoiceId", invoiceId, "ocrStatus", "MANUAL_REVIEW", "documentType", parsed.documentType(),
                    "message", "SALES_RECEIPT".equals(parsed.documentType())
                            ? "This looks like a restaurant/POS sales receipt, not a supplier purchase bill. No inventory products were extracted."
                            : responseMessage);
        }
        jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET OCR_STATUS='EXTRACTED',OCR_TEXT=?,UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=?",
                extracted, LocalDateTime.now(), invoiceId, sellerId);
        insertDraftLines(invoiceId, extracted);
        return Map.of("invoiceId", invoiceId, "ocrStatus", "EXTRACTED", "documentType", parsed.documentType(),
                "message", "Bill re-read. Review every suggested product before adding stock.");
    }

    private void insertDraftLines(String invoiceId, String text) {
        SellerInvoiceLineParser.ParseResult parsed = parser.parse(text);
        int line = 0;
        for (SellerInvoiceLineParser.Candidate candidate : parsed.lines()) {
            line++;
            jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS (ITEM_ID,INVOICE_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,CONFIDENCE,REVIEW_STATUS,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                    "invi-" + UUID.randomUUID(), invoiceId, line, candidate.name(), candidate.quantity(),
                    candidate.unit(), candidate.unitCost(), candidate.confidence(), "PENDING",
                    LocalDateTime.now(), LocalDateTime.now());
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

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static boolean validSignature(String mime, byte[] bytes) {
        if ("image/jpeg".equals(mime)) return bytes.length > 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216;
        if ("image/png".equals(mime)) return bytes.length > 8 && (bytes[0] & 255) == 137
                && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71;
        return bytes.length > 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
    }

    private static String message(SellerInvoiceLineParser.ParseResult parsed) {
        return "SALES_RECEIPT".equals(parsed.documentType())
                ? "This looks like a restaurant/POS sales receipt, not a supplier purchase bill. No inventory products were extracted."
                : parsed.lines().isEmpty()
                ? "No reliable product rows were found. Add products manually or upload a clearer supplier bill."
                : "Bill uploaded. Review every suggested product before adding stock.";
    }
}
