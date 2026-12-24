package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SellerRegistrationOtpConfigService;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SellerRegistrationOtpConfigController {
    private final SellerRegistrationOtpConfigService config;

    @GetMapping({"/seller-registration/otp-settings", "/registration/otp-settings"})
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Public seller registration OTP requirements", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerRegistrationOtpPublicRequirements.class)))
    public Map<String, Object> publicSettings() {
        Map<String, Object> current = config.get();
        return Map.of("emailOtpRequired", current.get("emailOtpEnabled"),
                "mobileOtpRequired", current.get("mobileOtpEnabled"));
    }

    @GetMapping("/admin/seller-registration/otp-settings")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Admin seller registration OTP settings", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerRegistrationOtpSettingsView.class)))
    public Map<String, Object> adminSettings() { return config.get(); }

    @GetMapping("/admin/seller-registration/otp-settings/history")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Recent seller registration OTP settings changes", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerRegistrationOtpHistory.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated administrator session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator role required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String, Object> adminHistory(@RequestParam(defaultValue = "20") int limit) {
        return Map.of("items", config.history(limit));
    }

    @PutMapping("/admin/seller-registration/otp-settings")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller registration OTP settings", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerRegistrationOtpSettingsView.class)))
    public Map<String, Object> update(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Email and mobile registration OTP channel flags; at least one must remain enabled", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerRegistrationOtpConfigurationUpdate.class))) @RequestBody Map<String, Boolean> body) {
        if (body == null || body.get("emailOtpEnabled") == null || body.get("mobileOtpEnabled") == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Both email and mobile OTP settings are required");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity user)
                || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Authenticated administrator identity is required");
        }
        String actor = user.getUserId();
        return config.update(body.get("emailOtpEnabled"), body.get("mobileOtpEnabled"), actor);
    }
}
