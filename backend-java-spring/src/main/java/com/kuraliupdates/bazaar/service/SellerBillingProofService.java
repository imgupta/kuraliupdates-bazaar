package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Blob;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerBillingProofService {
    private static final long MAX_PROOF_BYTES = 5L * 1024 * 1024;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String,Object>> listProofs(String topupId) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=?",
                Integer.class, topupId);
        if (exists == null || exists == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Top-up not found");
        }
        return jdbc.queryForList("""
            SELECT PROOF_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,UPLOADED_AT
            FROM SELLER_PREPAID_TOPUP_PROOFS WHERE TOPUP_ID=? ORDER BY UPLOADED_AT DESC
            """, topupId);
    }

    @Transactional(readOnly = true)
    public Map<String,Object> loadProof(String topupId, String proofId) {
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
            if (stored instanceof byte[] raw) {
                bytes = raw;
            } else if (stored instanceof Blob blob) {
                long length = blob.length();
                if (length > MAX_PROOF_BYTES) {
                    throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "Stored proof exceeds the upload limit");
                }
                bytes = blob.getBytes(1, (int) length);
            } else {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Unsupported stored proof representation");
            }
        } catch (SQLException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read payment proof");
        }

        return Map.of(
                "fileName", String.valueOf(proof.get("FILE_NAME")).replaceAll("[^A-Za-z0-9._-]", "_"),
                "contentType", String.valueOf(proof.get("CONTENT_TYPE")),
                "bytes", bytes);
    }
}
