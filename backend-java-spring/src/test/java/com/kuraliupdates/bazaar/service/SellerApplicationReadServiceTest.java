package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationReadServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private ObjectMapper mapper;
    @InjectMocks private SellerApplicationReadService service;

    private static String hash(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void adminReadReturnsApplicationProjectionWithoutTokenSecrets() throws Exception {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("details", Map.of("shopName", "Kurali Store"));
        row.put("status", "IN_REVIEW");
        row.put("statusReason", null);
        row.put("assignedTo", "admin-1");
        row.put("updatedAt", Timestamp.valueOf(LocalDateTime.now()));
        row.put("tokenHash", hash("secret-token"));
        row.put("tokenExpiresAt", Timestamp.valueOf(LocalDateTime.now().plusDays(1)));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of(row));

        Map<String, Object> result = service.read("app-1", false, null);

        assertEquals("app-1", result.get("applicationId"));
        assertFalse(result.containsKey("tokenHash"));
        assertFalse(result.containsKey("tokenExpiresAt"));
    }

    @Test
    void sellerReadRequiresConstantTimeTokenMatchAndUnexpiredToken() throws Exception {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("details", Map.of("shopName", "Kurali Store"));
        row.put("status", "IN_PROGRESS");
        row.put("statusReason", null);
        row.put("assignedTo", null);
        row.put("updatedAt", Timestamp.valueOf(LocalDateTime.now()));
        row.put("tokenHash", hash("valid-token"));
        row.put("tokenExpiresAt", Timestamp.valueOf(LocalDateTime.now().plusDays(1)));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of(row));

        assertEquals("app-1", service.read("app-1", true, "valid-token").get("applicationId"));
        assertThrows(ApiException.class, () -> service.read("app-1", true, "wrong-token"));
    }

    @Test
    void expiredAndMissingApplicationsAreRejected() {
        Map<String, Object> expired = new java.util.LinkedHashMap<>();
        expired.put("details", Map.of());
        expired.put("status", "IN_PROGRESS");
        expired.put("statusReason", null);
        expired.put("assignedTo", null);
        expired.put("updatedAt", Timestamp.valueOf(LocalDateTime.now()));
        expired.put("tokenHash", "hash");
        expired.put("tokenExpiresAt", Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(expired)).thenReturn(List.of());

        assertThrows(ApiException.class, () -> service.read("app-1", true, "token"));
        assertThrows(ApiException.class, () -> service.read("missing", false, null));
    }
}
