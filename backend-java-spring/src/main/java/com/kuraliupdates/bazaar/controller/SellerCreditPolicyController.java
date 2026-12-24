package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerCreditPolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SellerCreditPolicyController {
    private final SellerCreditPolicyService creditPolicies;
    private final AuthService authService;
    private final SellerRepository sellers;

    @GetMapping("/admin/seller-credit/sellers/{sellerId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCreditAssessment.class)))
    public Map<String,Object> getSellerPolicy(@PathVariable String sellerId, Authentication actor) {
        requireAdmin(actor);
        try {
            return creditPolicies.sellerAssessment(sellerId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Seller not found");
        }
    }

    @PutMapping("/admin/seller-credit/sellers/{sellerId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCreditAssessment.class)))
    public Map<String,Object> updateSellerPolicy(@PathVariable String sellerId,
            @RequestBody SellerCreditPolicyService.PolicyChange request, Authentication actor) {
        requireAdmin(actor);
        try {
            return creditPolicies.updatePolicy(sellerId, request, actorUserId(actor));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Seller not found");
        }
    }

    @PutMapping("/admin/seller-credit/enforcement")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCreditEnforcementResult.class)))
    public Map<String,Object> updateEnforcement(@RequestBody EnforcementChange request, Authentication actor) {
        requireAdmin(actor);
        if (request == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Enforcement configuration is required");
        try {
            return creditPolicies.updateEnforcementMode(request.mode(), request.changeReason(),
                    request.evidenceReference(), actorUserId(actor));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @GetMapping("/sellers/me/credit-notices")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCreditNoticeRow.class))))
    public List<Map<String,Object>> sellerNotices(
            @RequestHeader(value="Authorization", required=false) String authorization) {
        return creditPolicies.sellerNotices(currentSeller(authorization).getSellerId());
    }

    @PostMapping("/sellers/me/credit-notices/{noticeId}/read")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller credit notice marked read", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCreditNoticeReadResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller-owned credit notice not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String,Object> markNoticeRead(
            @RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String noticeId) {
        String sellerId = currentSeller(authorization).getSellerId();
        try {
            creditPolicies.markNoticeRead(sellerId, noticeId);
            return Map.of("noticeId", noticeId, "read", true);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, ex.getMessage());
        }
    }

    private String actorUserId(Authentication actor) {
        if (actor == null || !(actor.getPrincipal() instanceof UserEntity user)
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
        return sellers.findByUserId(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Seller profile required"));
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
    }

    public record EnforcementChange(String mode, String changeReason, String evidenceReference) {}
}
