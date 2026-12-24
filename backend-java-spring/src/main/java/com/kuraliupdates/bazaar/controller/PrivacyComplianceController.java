package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.PrivacyComplianceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class PrivacyComplianceController {
    private final PrivacyComplianceService privacy;

    @GetMapping("/privacy/notice-metadata")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Privacy notice metadata", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyNoticeMetadata.class)))
    public Map<String, Object> noticeMetadata() {
        return privacy.noticeMetadata();
    }

    @PostMapping("/me/privacy/notice-acknowledgement")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Privacy notice acknowledgement result", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyRequestMutationResult.class)))
    public Map<String, Object> acknowledge(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Privacy notice version and language acknowledgement", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.PrivacyNoticeAcknowledgement.class))) @RequestBody Map<String, String> body, Authentication auth) {
        UserEntity user = currentUser(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy acknowledgement is required");
        return privacy.acknowledge(user.getUserId(), body);
    }

    @PostMapping("/me/privacy/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created privacy request", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyRequestMutationResult.class)))
    public Map<String, Object> createRequest(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Privacy request type and optional details", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.PrivacyRequestCreate.class))) @RequestBody Map<String, String> body, Authentication auth) {
        UserEntity user = currentUser(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy request details are required");
        return privacy.createRequest(user.getUserId(), body);
    }

    @GetMapping("/me/privacy/requests")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Privacy requests for the authenticated user", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyRequestView.class))))
    public List<Map<String, Object>> mine(Authentication auth) {
        UserEntity user = currentUser(auth);
        return privacy.mine(user.getUserId());
    }

    @GetMapping("/admin/privacy/requests")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Admin privacy request queue", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyRequestQueueItem.class))))
    public List<Map<String, Object>> queue(@RequestParam(defaultValue = "OPEN") String status, Authentication auth) {
        requireAdmin(auth);
        return privacy.queue(status);
    }

    @PutMapping("/admin/privacy/requests/{id}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated privacy request state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyRequestMutationResult.class)))
    public Map<String, Object> update(@PathVariable String id, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Privacy request resolution status and note", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.PrivacyRequestUpdate.class))) @RequestBody Map<String, String> body,
            Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy request update is required");
        return privacy.update(id, body, admin.getUserId());
    }

    @GetMapping("/admin/compliance/requirements")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stored compliance settings keyed by configuration name", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyConfigurationView.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator role required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String, String> config(Authentication auth) {
        requireAdmin(auth);
        return privacy.config();
    }

    @PutMapping("/admin/compliance/requirements")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Compliance settings updated", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.PrivacyConfigurationUpdateResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Missing, unsupported or invalid compliance setting", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator role required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String, Object> configure(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Map of allowed compliance setting keys to string values", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.PrivacyComplianceConfigurationUpdate.class))) @RequestBody Map<String, String> values, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        if (values == null || values.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one compliance setting is required");
        return privacy.configure(values, admin.getUserId());
    }

    private UserEntity currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated account required");
        }
        return user;
    }

    private UserEntity requireAdmin(Authentication authentication) {
        UserEntity user = currentUser(authentication);
        if (!"ADMIN".equalsIgnoreCase(user.getRole()) && !Integer.valueOf(1).equals(user.getIsAdmin())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
        return user;
    }
}
