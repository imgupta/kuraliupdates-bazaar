package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SellerApplicationReviewService {
    private final JdbcTemplate jdbc;
    private final MalwareScanner scanner;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of("GST_CERTIFICATE", "FSSAI_CERTIFICATE",
            "SHOP_FRONT_PHOTO", "SHOP_INTERIOR_PHOTO", "TRADE_LICENSE", "UDYAM_CERTIFICATE");
    private static final Set<String> MIMES = Set.of("application/pdf", "image/jpeg", "image/png");

    @Transactional
    public Map<String,Object> upload(String id, String type, String fileName, String contentType,
                                     long fileSize, byte[] bytes, String actor) {
        String normalized = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        String mime = Objects.toString(contentType, "").toLowerCase(Locale.ROOT);
        if (!TYPES.contains(normalized)) throw new ApiException(HttpStatus.BAD_REQUEST,"Unsupported document type");
        if (fileSize <= 0 || fileSize > MAX_BYTES || bytes == null || bytes.length == 0
                || bytes.length > MAX_BYTES || !MIMES.contains(mime)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"Upload a PDF, JPEG or PNG file up to 5 MB");
        }
        if (!signature(mime,bytes)) throw new ApiException(HttpStatus.BAD_REQUEST,"File signature does not match content type");
        if ("SELLER".equals(actor)) {
            List<String> statuses = jdbc.queryForList(
                    "SELECT STATUS FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=? FOR UPDATE",
                    String.class, id);
            if (statuses.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
            if (!Set.of("DRAFT", "IN_PROGRESS", "ACTION_REQUIRED").contains(statuses.get(0))) {
                throw new ApiException(HttpStatus.CONFLICT, "Documents cannot be changed after submission");
            }
        } else {
            lockApplication(id);
        }
        String docId="sappdoc-"+UUID.randomUUID();
        String name=Objects.toString(fileName,"document").replaceAll("[^A-Za-z0-9._-]","_");
        jdbc.update("INSERT INTO SELLER_APPLICATION_DOCUMENTS (DOCUMENT_ID,APPLICATION_ID,DOCUMENT_TYPE,FILE_NAME,CONTENT_TYPE,FILE_SIZE,DOCUMENT_DATA,SCAN_STATUS,VERIFICATION_STATUS,UPLOADED_BY,UPLOADED_AT) VALUES (?,?,?,?,?,?,?,'QUARANTINED','PENDING',?,?)",
                docId,id,normalized,name,mime,(long)bytes.length,bytes,actor,LocalDateTime.now());
        String scan="NOT_SCANNED";
        if (configEnabled("SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED", true)) {
            scan="SCAN_FAILED";
            try { scan=scanner.scan(bytes)==MalwareScanner.ScanResult.CLEAN?"CLEAN":"INFECTED"; }
            catch(RuntimeException ignored) { /* fail closed: document remains unavailable */ }
        }
        jdbc.update("UPDATE SELLER_APPLICATION_DOCUMENTS SET SCAN_STATUS=?,SCANNED_AT=? WHERE DOCUMENT_ID=?",
                scan,"SCAN_FAILED".equals(scan)?null:LocalDateTime.now(),docId);
        record(id,actor,"DOCUMENT_UPLOADED",normalized+":"+scan);
        return Map.of("documentId",docId,"documentType",normalized,"scanStatus",scan,
                "verificationStatus","PENDING","message","Documents are quarantined unless the malware scan succeeds");
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> documents(String id) {
        requireApplication(id);
        return jdbc.query("SELECT DOCUMENT_ID,DOCUMENT_TYPE,FILE_NAME,FILE_SIZE,SCAN_STATUS,VERIFICATION_STATUS,REJECTION_REASON,UPLOADED_AT FROM SELLER_APPLICATION_DOCUMENTS WHERE APPLICATION_ID=? ORDER BY UPLOADED_AT DESC",
                (rs,n)->Map.of("documentId",rs.getString(1),"documentType",rs.getString(2),"fileName",rs.getString(3),
                        "fileSize",rs.getLong(4),"scanStatus",rs.getString(5),"verificationStatus",rs.getString(6),
                        "rejectionReason",Objects.toString(rs.getString(7),""),"uploadedAt",rs.getTimestamp(8)),id);
    }

    private boolean configEnabled(String key, boolean fallback) {
        try { return "true".equalsIgnoreCase(Objects.toString(jdbc.queryForObject(
                "SELECT CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY=?", String.class, key),
                Boolean.toString(fallback))); }
        catch (org.springframework.dao.EmptyResultDataAccessException ex) { return fallback; }
    }

    private boolean signature(String mime,byte[] b) {
        if("application/pdf".equals(mime)) return b.length>=4&&b[0]=='%'&&b[1]=='P'&&b[2]=='D'&&b[3]=='F';
        if("image/png".equals(mime)) return b.length>=8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71;
        return b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255;
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> audit(String id) {
        requireApplication(id);
        return jdbc.query("SELECT ACTOR,ACTION,DETAILS,CREATED_AT FROM SELLER_APPLICATION_AUDIT WHERE APPLICATION_ID=? ORDER BY CREATED_AT DESC FETCH FIRST 200 ROWS ONLY",
                (rs,n) -> {
                    Map<String,Object> row = new LinkedHashMap<>();
                    row.put("actor",rs.getString(1)); row.put("action",rs.getString(2));
                    row.put("details",rs.getString(3)); row.put("createdAt",rs.getTimestamp(4));
                    return row;
                }, id);
    }

    @Transactional
    public Map<String,Object> assign(String id, String assignee, String actor) {
        lockApplication(id);
        if (assignee != null) assignee = assignee.trim();
        if (assignee != null && !assignee.isBlank()) {
            Integer activeAdmin = jdbc.queryForObject("SELECT COUNT(*) FROM USERS WHERE USER_ID=? AND IS_ADMIN=1 AND ACCOUNT_STATUS='ACTIVE'",Integer.class,assignee);
            if (activeAdmin == null || activeAdmin == 0)
                throw new ApiException(HttpStatus.BAD_REQUEST,"Choose an active administrator from the assignment list");
        }
        String assignedUserId = assignee == null || assignee.isBlank() ? null : assignee;
        jdbc.update("UPDATE SELLER_APPLICATIONS SET ASSIGNED_TO=?,UPDATED_AT=? WHERE APPLICATION_ID=?",
                assignedUserId, LocalDateTime.now(), id);
        record(id,actor,"ASSIGNMENT_CHANGED",assignedUserId == null ? "Assignment cleared" : "Assigned to administrator " + assignedUserId);
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("applicationId",id); result.put("assignedTo",assignedUserId);
        return result;
    }

    @Transactional
    public Map<String,Object> reviewDocument(String id, String documentId, String decision, String reason, String actor) {
        decision = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("VERIFIED","REJECTED").contains(decision))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Decision must be VERIFIED or REJECTED");
        if ("REJECTED".equals(decision) && (reason == null || reason.isBlank()))
            throw new ApiException(HttpStatus.BAD_REQUEST,"A correction reason is required when rejecting a document");
        if (reason != null && reason.length() > 1000)
            throw new ApiException(HttpStatus.BAD_REQUEST,"Correction reason must be 1000 characters or fewer");
        List<String> scan = jdbc.query("SELECT SCAN_STATUS FROM SELLER_APPLICATION_DOCUMENTS WHERE DOCUMENT_ID=? AND APPLICATION_ID=? FOR UPDATE",
                (rs,n) -> rs.getString(1), documentId,id);
        if (scan.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND,"Application document not found");
        if ("VERIFIED".equals(decision) && !"CLEAN".equals(scan.get(0)))
            throw new ApiException(HttpStatus.CONFLICT,"Only malware-scanned clean documents can be verified");
        String normalizedReason = "REJECTED".equals(decision) ? reason.trim() : null;
        jdbc.update("UPDATE SELLER_APPLICATION_DOCUMENTS SET VERIFICATION_STATUS=?,REJECTION_REASON=? WHERE DOCUMENT_ID=? AND APPLICATION_ID=?",
                decision,normalizedReason,documentId,id);
        record(id,actor,"DOCUMENT_"+decision,documentId + ("REJECTED".equals(decision) ? ": " + normalizedReason : ""));
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("documentId",documentId); result.put("verificationStatus",decision);
        result.put("rejectionReason",normalizedReason);
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String,Object> download(String id, String documentId) {
        List<Map<String,Object>> files = jdbc.query(
                "SELECT FILE_NAME,CONTENT_TYPE,DOCUMENT_DATA,SCAN_STATUS FROM SELLER_APPLICATION_DOCUMENTS WHERE DOCUMENT_ID=? AND APPLICATION_ID=?",
                (rs,n) -> {
                    Map<String,Object> row = new HashMap<>();
                    row.put("name",rs.getString(1)); row.put("type",rs.getString(2));
                    row.put("data",rs.getBytes(3)); row.put("scan",rs.getString(4)); return row;
                }, documentId,id);
        if (files.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND,"Application document not found");
        Map<String,Object> file = files.get(0);
        if (!"CLEAN".equals(file.get("scan")))
            throw new ApiException(HttpStatus.CONFLICT,"Document is quarantined because it has not passed malware scanning");
        Map<String,Object> result = new LinkedHashMap<>();
        String name = Objects.toString(file.get("name"),"document").replaceAll("[\\r\\n\\\"]","_");
        result.put("name",name); result.put("type",file.get("type")); result.put("data",file.get("data"));
        return result;
    }

    private void lockApplication(String id) {
        List<String> rows = jdbc.queryForList(
                "SELECT APPLICATION_ID FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=? FOR UPDATE",
                String.class, id);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
    }

    private void requireApplication(String id) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=?",Integer.class,id);
        if (count == null || count == 0) throw new ApiException(HttpStatus.NOT_FOUND,"Seller application not found");
    }
    private void record(String id,String actor,String action,String details) {
        jdbc.update("INSERT INTO SELLER_APPLICATION_AUDIT (AUDIT_ID,APPLICATION_ID,ACTOR,ACTION,DETAILS,CREATED_AT) VALUES (?,?,?,?,?,?)",
                "saud-" + UUID.randomUUID(),id,actor,action,details,LocalDateTime.now());
    }
}
