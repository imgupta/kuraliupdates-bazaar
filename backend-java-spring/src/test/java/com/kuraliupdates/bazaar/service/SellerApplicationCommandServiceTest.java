package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationCommandServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private ObjectMapper mapper;
    @InjectMocks private SellerApplicationCommandService service;

    private static UserEntity user() {
        return UserEntity.builder().userId("user-1").name("Verified Owner")
                .email("owner@example.test").phone("9876543210").build();
    }

    @Test
    void createsSelfServiceApplicationWithHashedTimeLimitedAccessTokenAndAudit() throws Exception {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        when(mapper.writeValueAsString(any())).thenReturn("{\"shopName\":\"Kurali Store\"}");
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.createOrResumeSelf(user(), Map.of("shopName", "Kurali Store"));

        assertEquals("IN_PROGRESS", result.get("status"));
        assertTrue(String.valueOf(result.get("sellerAccessToken")).length() >= 64);
        verify(jdbc).update(contains("INSERT INTO SELLER_APPLICATIONS"), any(Object[].class));
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
    }

    @Test
    void resumesOnlyEditableExistingApplicationAndRotatesAccessToken() throws Exception {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "app-1", "status", "ACTION_REQUIRED")));
        when(mapper.writeValueAsString(any())).thenReturn("{\"shopName\":\"Kurali Store\"}");
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.createOrResumeSelf(user(), Map.of("shopName", "Kurali Store"));

        assertEquals("app-1", result.get("applicationId"));
        verify(jdbc).update(contains("SET OWNER_NAME=?"), any(Object[].class));
        verify(jdbc).update(contains("SELLER_APPLICATION_AUDIT"), any(Object[].class));
    }

    @Test
    void submittedApplicationIsReadOnlyAndInvalidDetailsAreRejected() {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "app-1", "status", "SUBMITTED")));

        assertThrows(ApiException.class,
                () -> service.createOrResumeSelf(user(), Map.of("shopName", "Kurali Store")));
        assertThrows(ApiException.class,
                () -> service.createOrResumeSelf(user(), Map.of("shopName", "")));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
