package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AdminSellerBillingProofController {
    private final JdbcTemplate jdbc;

    @GetMapping("/admin/seller-billing/topups/{topupId}/proofs")
    public List<Map<String,Object>> listProofs(@PathVariable String topupId, Authentication actor) {
        requireAdmin(actor);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=?", Integer.class, topupId);
        if (exists == null || exists == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Top-up not found");
        return jdbc.queryForList("""
            SELECT PROOF_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,UPLOADED_AT
            FROM SELLER_PREPAID_TOPUP_PROOFS WHERE TOPUP_ID=? ORDER BY UPLOADED_AT DESC
            """, topupId);
    }

    @GetMapping("/admin/seller-billing/topups/{topupId}/proofs/{proofId}")
    public ResponseEntity<byte[]> downloadProof(@PathVariable String topupId, @PathVariable String proofId,
            Authentication actor) {
        requireAdmin(actor);
        Map<String,Object> proof;
        try {
            proof = jdbc.queryForMap("""
                SELECT FILE_NAME,CONTENT_TYPE,FILE_BYTES FROM SELLER_PREPAID_TOPUP_PROOFS
                WHERE TOPUP_ID=? AND PROOF_ID=?
                """, topupId, proofId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Payment proof not found");
        }
        byte[] bytes;
        try {
            Object stored = proof.get("FILE_BYTES");
            if (stored instanceof byte[] raw) bytes = raw;
            else if (stored instanceof java.sql.Blob blob) {
                long length = blob.length();
                if (length > 5L * 1024 * 1024) throw new IllegalStateException("Stored proof exceeds the upload limit");
                bytes = blob.getBytes(1, (int) length);
            } else throw new IllegalStateException("Unsupported stored proof representation");
        } catch (java.sql.SQLException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read payment proof");
        }
        String type = String.valueOf(proof.get("CONTENT_TYPE"));
        String name = String.valueOf(proof.get("FILE_NAME")).replaceAll("[^A-Za-z0-9._-]", "_");
        MediaType mediaType = MediaType.parseMediaType(type);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(bytes);
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
    }
}
