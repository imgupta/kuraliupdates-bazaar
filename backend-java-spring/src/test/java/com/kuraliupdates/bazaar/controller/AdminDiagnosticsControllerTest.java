package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminDiagnosticsService;
import com.kuraliupdates.bazaar.service.AdminDatabaseWorkspaceService;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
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

        Map<String, Object> response = new AdminDiagnosticsController(diagnostics, mock(AdminDatabaseWorkspaceService.class), mock(AuthService.class)).getDiagnostics(auth, null, null);

        assertEquals(expected.get("readOnly"), response.get("readOnly"));
        assertEquals(expected.get("database"), response.get("database"));
        assertEquals(false, response.get("databaseWorkspaceEnabled"));
        verify(diagnostics).getDiagnostics("admin-check@example.com");
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void delegatesUnknownIdentityWhenAuthenticationPrincipalIsNotAUser() {
        AdminDiagnosticsService diagnostics = mock(AdminDiagnosticsService.class);
        Map<String, Object> expected = Map.of("readOnly", true);
        when(diagnostics.getDiagnostics(null)).thenReturn(expected);

        var auth = new UsernamePasswordAuthenticationToken("unexpected-principal", "opaque", List.of());

        Map<String, Object> response = new AdminDiagnosticsController(diagnostics, mock(AdminDatabaseWorkspaceService.class), mock(AuthService.class)).getDiagnostics(auth, null, null);

        assertEquals(expected.get("readOnly"), response.get("readOnly"));
        assertEquals(expected.get("database"), response.get("database"));
        assertEquals(false, response.get("databaseWorkspaceEnabled"));
        verify(diagnostics).getDiagnostics(null);
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void queryRequiresStagingWorkspaceAndRootAdminAuthority() {
        var diagnostics = mock(AdminDiagnosticsService.class);
        var workspace = mock(AdminDatabaseWorkspaceService.class);
        var authService = mock(AuthService.class);
        var controller = new AdminDiagnosticsController(diagnostics, workspace, authService);
        var actor = UserEntity.builder().userId("test-admin").email("test@example.invalid").build();
        var admin = new UsernamePasswordAuthenticationToken(actor, "synthetic", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var buyer = new UsernamePasswordAuthenticationToken(actor, "synthetic", List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class,
                () -> controller.getDiagnostics(admin, "TABLE_INVENTORY", null)).getStatus());
        when(workspace.enabled()).thenReturn(true);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.getDiagnostics(buyer, "TABLE_INVENTORY", null)).getStatus());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.getDiagnostics(admin, "TABLE_INVENTORY", null)).getStatus());
        verify(workspace, never()).run(anyString(), anyString(), isNull());
        when(authService.isRootAdminAccount(actor)).thenReturn(true);
        var result = new AdminDatabaseWorkspaceService.QueryResult("TABLE_INVENTORY", List.of("Table"),
                List.of(List.of("USERS")), false, 100, true, "2027-01-02T00:00:00Z");
        when(workspace.run("test-admin", "TABLE_INVENTORY", null)).thenReturn(result);
        assertEquals(result, controller.getDiagnostics(admin, "TABLE_INVENTORY", null).get("queryResult"));
        verifyNoInteractions(diagnostics);
    }
}
