package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerBillingProofService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AdminSellerBillingProofController {
    private final SellerBillingProofService proofs;

    @GetMapping("/admin/seller-billing/topups/{topupId}/proofs")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminTopupProofRow.class))))
    public List<Map<String,Object>> listProofs(@PathVariable String topupId, Authentication actor) {
        requireAdmin(actor);
        return proofs.listProofs(topupId);
    }

    @GetMapping("/admin/seller-billing/topups/{topupId}/proofs/{proofId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Top-up proof bytes", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = byte[].class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Top-up or proof not found", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<byte[]> downloadProof(@PathVariable String topupId, @PathVariable String proofId,
            Authentication actor) {
        requireAdmin(actor);
        Map<String,Object> proof = proofs.loadProof(topupId, proofId);
        MediaType mediaType = MediaType.parseMediaType(String.valueOf(proof.get("contentType")));
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + proof.get("fileName") + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body((byte[]) proof.get("bytes"));
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
    }
}
