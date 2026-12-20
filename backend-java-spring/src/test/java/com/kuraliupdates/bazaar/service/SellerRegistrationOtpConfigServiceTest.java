package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SellerRegistrationOtpConfigServiceTest {
    private static final String GET_SQL = "SELECT EMAIL_OTP_ENABLED, MOBILE_OTP_ENABLED, UPDATED_BY, UPDATED_AT FROM SELLER_REGISTRATION_OTP_CONFIG WHERE CONFIG_ID='GLOBAL'";

    @Test
    void refusesToDisableBothContactVerificationChannelsBeforeDatabaseAccess() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SellerRegistrationOtpConfigService service = new SellerRegistrationOtpConfigService(jdbc);
        ApiException error = assertThrows(ApiException.class, () -> service.update(false, false, "admin-user-id"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(jdbc);
    }

    @Test
    void changedSettingsWriteBeforeAndAfterValuesWithAuthenticatedActor() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SellerRegistrationOtpConfigService service = new SellerRegistrationOtpConfigService(jdbc);
        Map<String,Object> previous = Map.of("emailOtpEnabled", false, "mobileOtpEnabled", true);
        Map<String,Object> updated = Map.of("emailOtpEnabled", true, "mobileOtpEnabled", true);
        when(jdbc.queryForObject(eq(GET_SQL), any(RowMapper.class))).thenReturn(previous, updated);
        Map<String,Object> result = service.update(true, true, "admin-1");
        assertEquals(true, result.get("emailOtpEnabled"));
        verify(jdbc).update(startsWith("INSERT INTO SELLER_REGISTRATION_OTP_CONFIG_AUDIT"), any(), any(), any(), any(), any(), any(), any());
        verify(jdbc).update(startsWith("UPDATE SELLER_REGISTRATION_OTP_CONFIG"), any(), any(), any(), any());
    }

    @Test
    void unchangedSettingsDoNotCreateSpuriousAuditRows() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SellerRegistrationOtpConfigService service = new SellerRegistrationOtpConfigService(jdbc);
        Map<String,Object> current = Map.of("emailOtpEnabled", true, "mobileOtpEnabled", false);
        when(jdbc.queryForObject(eq(GET_SQL), any(RowMapper.class))).thenReturn(current, current);
        service.update(true, false, "admin-1");
        verify(jdbc, never()).update(startsWith("INSERT INTO SELLER_REGISTRATION_OTP_CONFIG_AUDIT"), any(), any(), any(), any(), any(), any());
        verify(jdbc, never()).update(startsWith("UPDATE SELLER_REGISTRATION_OTP_CONFIG"), any(), any(), any(), any());
    }

    @Test
    void historyClampsRequestedLimitToSafeRange() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SellerRegistrationOtpConfigService service = new SellerRegistrationOtpConfigService(jdbc);
        when(jdbc.query(contains("FETCH FIRST 1 ROWS ONLY"), any(RowMapper.class))).thenReturn(List.of());
        when(jdbc.query(contains("FETCH FIRST 50 ROWS ONLY"), any(RowMapper.class))).thenReturn(List.of());
        assertTrue(service.history(0).isEmpty());
        assertTrue(service.history(500).isEmpty());
        verify(jdbc).query(contains("FETCH FIRST 1 ROWS ONLY"), any(RowMapper.class));
        verify(jdbc).query(contains("FETCH FIRST 50 ROWS ONLY"), any(RowMapper.class));
    }
}
