package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminDiagnosticsService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AdminDiagnosticsControllerTest {

    @Test
    void extractsSignedInAdminEmailAndDelegatesDiagnosticsToService() {
        AdminDiagnosticsService diagnostics = mock(AdminDiagnosticsService.class);
        Map<String, Object> expected = Map.of("readOnly", true, "database", Map.of("status", "UP"));
        when(diagnostics.getDiagnostics("admin-check@example.com")).thenReturn(expected);

        UserEntity admin = UserEntity.builder()
                .email("admin-check@example.com").name("Admin").userId("admin-1").build();
        var auth = new UsernamePasswordAuthenticationToken(admin, "opaque", List.of());

        Map<String, Object> response = new AdminDiagnosticsController(diagnostics).getDiagnostics(auth);

        assertEquals(expected, response);
        verify(diagnostics).getDiagnostics("admin-check@example.com");
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void delegatesUnknownIdentityWhenAuthenticationPrincipalIsNotAUser() {
        AdminDiagnosticsService diagnostics = mock(AdminDiagnosticsService.class);
        Map<String, Object> expected = Map.of("readOnly", true);
        when(diagnostics.getDiagnostics(null)).thenReturn(expected);

        var auth = new UsernamePasswordAuthenticationToken("unexpected-principal", "opaque", List.of());

        Map<String, Object> response = new AdminDiagnosticsController(diagnostics).getDiagnostics(auth);

        assertEquals(expected, response);
        verify(diagnostics).getDiagnostics(null);
        verifyNoMoreInteractions(diagnostics);
    }
}
