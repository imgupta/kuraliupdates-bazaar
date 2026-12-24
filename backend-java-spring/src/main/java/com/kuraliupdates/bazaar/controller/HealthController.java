package com.kuraliupdates.bazaar.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "System Health", description = "Service liveness and database readiness probes")
public class HealthController {
    private final DataSource dataSource;
    private final String renderGitCommit;

    public HealthController(DataSource dataSource,
            @Value("${RENDER_GIT_COMMIT:unknown}") String renderGitCommit) {
        this.dataSource = dataSource;
        this.renderGitCommit = renderGitCommit;
    }

    /**
     * Process liveness only. Deliberately does not acquire a connection or
     * report database health; safe for platform startup probes.
     */
    @GetMapping("/health/live")
    @Operation(summary = "API process liveness; does not inspect database connectivity")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Process is live; database connectivity is not checked", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SystemHealthProbe.class)))
    public ResponseEntity<Map<String, Object>> checkLiveness() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "kuraliupdates-bazaar-api");
        response.put("status", "UP");
        response.put("probe", "liveness");
        response.put("timestamp", System.currentTimeMillis());
        return ResponseEntity.ok(response);
    }

    /** Database readiness check; Flyway has already completed before the web server starts. */
    @GetMapping({"/health", "/health/ready"})
    @Operation(summary = "Database and migration readiness check")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Database connection is valid", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SystemHealthProbe.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "Database connection is unavailable or invalid; no exception details are exposed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SystemHealthProbe.class)))
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "kuraliupdates-bazaar-api");
        response.put("commit", renderGitCommit);
        response.put("timestamp", System.currentTimeMillis());

        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(3);
            if (!valid) {
                response.put("status", "DEGRADED");
                response.put("database", "UNAVAILABLE");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
            }
            response.put("status", "UP");
            response.put("database", "UP");
            return ResponseEntity.ok(response);
        } catch (SQLException ex) {
            // Do not expose connection strings, schema names, credentials or exception details.
            response.put("status", "DEGRADED");
            response.put("database", "UNAVAILABLE");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }
    }
}
