package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminDiagnosticsService;
import com.kuraliupdates.bazaar.service.AdminDatabaseWorkspaceService;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.exception.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/diagnostics")
@RequiredArgsConstructor
@Tag(name = "Admin Diagnostics", description = "Read-only database and migration diagnostics")
public class AdminDiagnosticsController {
    private final AdminDiagnosticsService diagnostics;
    private final AdminDatabaseWorkspaceService workspace;
    private final AuthService authService;

    @GetMapping
    @Operation(summary = "Inspect database connectivity, table counts and Flyway history without changing data")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Read-only diagnostics; individual probes report degraded or error status without failing the whole response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminDiagnosticsView.class)))
    public Map<String, Object> getDiagnostics(Authentication authentication,
            @RequestParam(value = "preset", required = false) String preset,
            @RequestParam(value = "table", required = false) String table) {
        UserEntity user = authentication != null && authentication.getPrincipal() instanceof UserEntity actor
                ? actor : null;
        // SecurityConfig and AdminMfaFilter remain mandatory on this same route.
        boolean root = authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))
                && authService.isRootAdminAccount(user);
        if (preset != null || table != null) {
            if (!workspace.enabled()) throw new ApiException(HttpStatus.NOT_FOUND, "Database workspace is unavailable");
            if (!root) throw new ApiException(HttpStatus.FORBIDDEN, "Root administrator required");
            var result = workspace.run(user.getUserId(), preset, table);
            return Map.of("checkedAt", result.checkedAt(), "readOnly", true, "queryResult", result);
        }
        var result = new LinkedHashMap<>(diagnostics.getDiagnostics(user == null ? null : user.getEmail()));
        result.put("databaseWorkspaceEnabled", root && workspace.enabled());
        return result;
    }
}
