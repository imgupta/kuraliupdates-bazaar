package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SellerApplicationReviewService;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/seller-applications")
public class SellerApplicationReviewController {
    private final SellerApplicationReviewService service;

    @GetMapping("/{id}/audit")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Up to 200 audit events ordered newest first", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationAuditRow.class))))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller application does not exist")
    public List<Map<String,Object>> audit(@PathVariable String id) {
        return service.audit(id);
    }

    @PatchMapping("/{id}/assignment")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller application administrator assignment", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationAssignmentResult.class)))
    public Map<String,Object> assign(@PathVariable String id, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Application assignment to an active admin user", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationAssignment.class))) @RequestBody Map<String,String> body, Authentication auth) {
        return service.assign(id, body == null ? null : body.get("assignedTo"), actorId(auth));
    }

    @PatchMapping("/{id}/documents/{documentId}/review")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller application document verification state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDocumentReviewResult.class)))
    public Map<String,Object> reviewDocument(@PathVariable String id, @PathVariable String documentId,
                                              @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Admin document verification decision and optional rejection reason", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationDocumentReview.class))) @RequestBody Map<String,String> body, Authentication auth) {
        return service.reviewDocument(id, documentId,
                body == null ? null : body.get("decision"),
                body == null ? null : body.get("reason"), actorId(auth));
    }

    private String actorId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)
                || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator session is required");
        }
        return user.getUserId();
    }

    @GetMapping("/{id}/documents/{documentId}/download")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Application document bytes with stored media type and attachment disposition", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = byte[].class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated administrator session required", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Application or document not found", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<byte[]> download(@PathVariable String id, @PathVariable String documentId) {
        Map<String,Object> file = service.download(id, documentId);
        MediaType type;
        try { type = MediaType.parseMediaType(Objects.toString(file.get("type"),MediaType.APPLICATION_OCTET_STREAM_VALUE)); }
        catch (Exception ignored) { type = MediaType.APPLICATION_OCTET_STREAM; }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename((String)file.get("name"), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options","nosniff")
                .body((byte[])file.get("data"));
    }
}
