package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerApplicationReadService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Transactional(readOnly = true)
    public Map<String, Object> read(String id, boolean tokenRequired, String token) {
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT APPLICATION_JSON,STATUS,STATUS_REASON,ASSIGNED_TO,UPDATED_AT,ACCESS_TOKEN_HASH,ACCESS_TOKEN_EXPIRES_AT FROM SELLER_APPLICATIONS WHERE APPLICATION_ID=?",
                (rs, row) -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    try {
                        result.put("details", mapper.readValue(rs.getString(1), new TypeReference<Map<String, Object>>() {}));
                    } catch (Exception ex) {
                        throw new IllegalStateException("Invalid stored application", ex);
                    }
                    result.put("status", rs.getString(2));
                    result.put("statusReason", rs.getString(3));
                    result.put("assignedTo", rs.getString(4));
                    result.put("updatedAt", rs.getTimestamp(5));
                    result.put("tokenHash", rs.getString(6));
                    result.put("tokenExpiresAt", rs.getTimestamp(7));
                    return result;
                }, id);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Seller application not found");
        Map<String, Object> result = rows.get(0);
        if (tokenRequired && (token == null || !constantEquals(String.valueOf(result.get("tokenHash")), hash(token))
                || result.get("tokenExpiresAt") == null
                || ((java.sql.Timestamp) result.get("tokenExpiresAt")).toLocalDateTime().isBefore(LocalDateTime.now()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Invalid seller application access token");
        }
        result.remove("tokenHash");
        result.remove("tokenExpiresAt");
        result.put("applicationId", id);
        return result;
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private boolean constantEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}
