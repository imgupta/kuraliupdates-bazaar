package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PrivacyComplianceServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private PrivacyComplianceService service;

    @Test
    void rejectsUnsupportedNoticeLanguageBeforePersistence() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.acknowledge("user-1", Map.of("version", "v1", "language", "fr")));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void acknowledgementUsesIdempotentMergeAndWritesAudit() {
        Map<String, Object> result = service.acknowledge("user-1", Map.of("version", "v1", "language", "HI"));
        assertEquals(true, result.get("success"));
        assertEquals("v1", result.get("version"));
        verify(jdbc).update(startsWith("MERGE INTO KU_PRIVACY_NOTICE_ACKS"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO KU_SECURITY_AUDIT_EVENTS"), any(Object[].class));
    }

    @Test
    void rejectsUnsupportedPrivacyRequestTypes() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.createRequest("user-1", Map.of("type", "DELETE_ALL")));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void createsUserScopedRequestAndAuditTogether() {
        Map<String, Object> result = service.createRequest("user-1",
            Map.of("type", "access", "details", "Please provide my data"));
        assertEquals(true, result.get("success"));
        assertEquals("OPEN", result.get("status"));
        verify(jdbc).update(startsWith("INSERT INTO KU_PRIVACY_REQUESTS"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO KU_SECURITY_AUDIT_EVENTS"), any(Object[].class));
    }

    @Test
    void rejectsClosingRequestWithoutResolutionNote() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.update("request-1", Map.of("status", "COMPLETED"), "admin-1"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void missingPrivacyRequestRemainsNotFound() {
        when(jdbc.update(startsWith("UPDATE KU_PRIVACY_REQUESTS"), any(Object[].class))).thenReturn(0);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.update("missing", Map.of("status", "IN_REVIEW"), "admin-1"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(jdbc, never()).update(startsWith("INSERT INTO KU_SECURITY_AUDIT_EVENTS"), any(Object[].class));
    }

    @Test
    void noticeMetadataReturnsSafeDefaultsWhenContactsAreNotConfigured() {
        Map<String,Object> result = service.noticeMetadata();

        assertEquals("2026-11-16-v1", result.get("version"));
        assertEquals("NOT_CONFIGURED", result.get("privacyContact"));
        assertEquals("NOT_CONFIGURED", result.get("grievanceContact"));
        assertEquals("DRAFT_CONTACTS_REQUIRE_CONFIGURATION", result.get("publicationStatus"));
        verify(jdbc).query(eq("SELECT CONFIG_KEY,CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG"),
                any(org.springframework.jdbc.core.RowCallbackHandler.class));
    }

    @Test
    void adminQueueValidatesStatusAndUsesOldestFirstReadProjection() {
        when(jdbc.query(contains("WHERE STATUS=? ORDER BY REQUESTED_AT"),
                any(org.springframework.jdbc.core.RowMapper.class), eq("OPEN"))).thenReturn(java.util.List.of());
        assertTrue(service.queue("open").isEmpty());
        verify(jdbc).query(contains("WHERE STATUS=? ORDER BY REQUESTED_AT"),
                any(org.springframework.jdbc.core.RowMapper.class), eq("OPEN"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.queue("CANCELLED"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void adminRequestUpdateAuditsValidReviewTransition() {
        when(jdbc.update(startsWith("UPDATE KU_PRIVACY_REQUESTS"), any(Object[].class))).thenReturn(1);

        Map<String,Object> result = service.update("request-1",
                Map.of("status", "IN_REVIEW", "resolutionNote", "Assigned for identity verification"), "admin-1");

        assertEquals("IN_REVIEW", result.get("status"));
        verify(jdbc).update(startsWith("UPDATE KU_PRIVACY_REQUESTS"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO KU_SECURITY_AUDIT_EVENTS"), any(Object[].class));
    }

    @Test
    void complianceConfigurationUpdatesOnlyAllowlistedValuesAndAuditsActor() {
        Map<String,String> values = Map.of("MINIMUM_REGISTRATION_AGE", "18", "SELLER_GST_REQUIRED", "false");

        Map<String,Object> result = service.configure(values, "admin-1");

        assertEquals(true, result.get("success"));
        assertTrue(result.containsKey("settings"));
        verify(jdbc, times(2)).update(startsWith("UPDATE KU_COMPLIANCE_CONFIG"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO KU_SECURITY_AUDIT_EVENTS"), any(Object[].class));
    }

    @Test
    void complianceConfigurationRejectsInvalidBooleanAndAgeBeforeAnyWrite() {
        ResponseStatusException boolError = assertThrows(ResponseStatusException.class,
                () -> service.configure(Map.of("SELLER_GST_REQUIRED", "yes"), "admin-1"));
        assertEquals(HttpStatus.BAD_REQUEST, boolError.getStatusCode());
        ResponseStatusException ageError = assertThrows(ResponseStatusException.class,
                () -> service.configure(Map.of("MINIMUM_REGISTRATION_AGE", "17"), "admin-1"));
        assertEquals(HttpStatus.BAD_REQUEST, ageError.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void minorRegistrationCannotBeEnabled() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.configure(Map.of("ALLOW_MINOR_REGISTRATION", "true"), "admin-1"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsUnsupportedComplianceSetting() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.configure(Map.of("UNKNOWN_SETTING", "true"), "admin-1"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(jdbc);
    }
}
