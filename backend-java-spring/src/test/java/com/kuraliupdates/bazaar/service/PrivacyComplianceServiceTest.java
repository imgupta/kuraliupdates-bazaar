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
