package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminDiagnosticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/admin/diagnostics")
@RequiredArgsConstructor
@Tag(name = "Admin Diagnostics", description = "Read-only database and migration diagnostics")
public class AdminDiagnosticsController {
    private final AdminDiagnosticsService diagnostics;

    @GetMapping
    @Operation(summary = "Inspect database connectivity, table counts and Flyway history without changing data")
    public Map<String, Object> getDiagnostics(Authentication authentication) {
        String signedInEmail = authentication != null && authentication.getPrincipal() instanceof UserEntity user
                ? user.getEmail() : null;
        return diagnostics.getDiagnostics(signedInEmail);
    }
}
