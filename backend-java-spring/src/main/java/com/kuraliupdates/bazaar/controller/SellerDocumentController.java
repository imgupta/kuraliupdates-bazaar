package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerDocumentService;
import com.kuraliupdates.bazaar.entity.SellerDocumentEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerDocumentController {
    private final AuthService authService;
    private final SellerRepository sellerRepository;
    private final SellerDocumentService documents;

    @PostMapping(value = "/sellers/me/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentUploadResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "202", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentUploadResult.class)))
    public ResponseEntity<Map<String,Object>> upload(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestParam String documentType, @RequestParam MultipartFile file) throws IOException {
        SellerEntity seller = currentSeller(auth);
        Map<String,Object> result = new LinkedHashMap<>(documents.upload(seller.getSellerId(), documentType,
                file.getOriginalFilename(), file.getContentType(), file.getBytes()));
        int status = (Integer) result.remove("httpStatus");
        return ResponseEntity.status(status).body(result);
    }

    @GetMapping("/sellers/me/documents")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentMetadata.class))))
    public List<Map<String,Object>> mine(
            @RequestHeader(value = "Authorization", required = false) String auth) {
        return documents.metadata(currentSeller(auth).getSellerId());
    }

    @GetMapping("/admin/sellers/{sellerId}/documents")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentMetadata.class))))
    public List<Map<String,Object>> adminList(@PathVariable String sellerId, Authentication auth) {
        admin(auth);
        return documents.metadata(sellerId);
    }

    @GetMapping("/admin/sellers/{sellerId}/documents/{documentId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Clean seller document bytes with stored media type and attachment disposition", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = byte[].class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated administrator session required", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator role required or document is not clean", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller or document not found", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<byte[]> download(@PathVariable String sellerId, @PathVariable String documentId,
                                           Authentication auth) {
        admin(auth);
        SellerDocumentEntity document = documents.findDocument(sellerId, documentId);
        documents.requireClean(document);
        String safeFileName = Optional.ofNullable(document.getFileName()).orElse("document")
                .replaceAll("[^A-Za-z0-9._-]", "_");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(document.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(safeFileName).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store, private")
                .header("X-Content-Type-Options", "nosniff")
                .body(document.getDocumentData());
    }

    @PostMapping("/admin/sellers/{sellerId}/documents/{documentId}/scan")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentScanResult.class)))
    public Map<String,Object> rescan(@PathVariable String sellerId, @PathVariable String documentId,
                                    Authentication auth) {
        admin(auth);
        return documents.rescan(sellerId, documentId);
    }

    @PostMapping("/admin/sellers/{sellerId}/documents/{documentId}/verification")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful operation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDocumentVerificationResult.class)))
    public Map<String,Object> verify(@PathVariable String sellerId, @PathVariable String documentId,
                                     @RequestParam String status, @RequestParam(required = false) String reason,
                                     Authentication auth) {
        admin(auth);
        return documents.verify(sellerId, documentId, status, reason, actorUserId(auth));
    }

    private String actorUserId(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity user)
                || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator session is required");
        }
        return user.getUserId();
    }

    private SellerEntity currentSeller(String authorization) {
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim() : null;
        UserEntity user = authService.requireUser(token);
        if (!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token)))
            throw new ApiException(HttpStatus.FORBIDDEN, "An active seller session is required");
        return sellerRepository.findByUserId(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Seller profile required"));
    }

    private void admin(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities().stream()
                .noneMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())))
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access required");
    }
}
