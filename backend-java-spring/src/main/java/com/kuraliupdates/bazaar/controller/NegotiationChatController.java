package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.NegotiationChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/negotiations")
@RequiredArgsConstructor
public class NegotiationChatController {
    private final NegotiationChatService negotiationChatService;
    private final com.kuraliupdates.bazaar.service.E2eRunTagging e2eRunTagging;

    @GetMapping
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Negotiation response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.NegotiationChatResult.class))))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active role not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<List<Map<String, Object>>> list(@RequestParam(defaultValue = "BUYER") String role, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, role);
        return ResponseEntity.ok(negotiationChatService.list(user, role));
    }

    @PostMapping
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Negotiation response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.NegotiationChatResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid product, opening message or verified email", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Buyer role required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Product not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Product or bargain state prevents opening", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<Map<String, Object>> open(
            @RequestBody OpenChatRequest request,
            @RequestHeader(value = "X-E2E-Run-Id", required = false) String runId,
            @RequestHeader(value = "X-E2E-Flow-Token", required = false) String e2eToken,
            Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, "BUYER");
        String e2eRunId = e2eRunTagging.optionalRunId(runId, e2eToken);
        return ResponseEntity.ok(negotiationChatService.open(user, request, e2eRunId));
    }

    @GetMapping("/notifications")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Negotiation response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.NegotiationNotificationResult.class))))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active role not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<List<Map<String, Object>>> notifications(
            @RequestParam(defaultValue = "BUYER") String role, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, role);
        return ResponseEntity.ok(negotiationChatService.notifications(user, role));
    }

    @PostMapping("/notifications/{notificationId}/read")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Notification marked read", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active role or notification ownership required", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Void> markNotificationRead(
            @PathVariable String notificationId,
            @RequestHeader(value = "X-Active-Role", defaultValue = "BUYER") String role,
            Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, role);
        negotiationChatService.markNotificationRead(user, role, notificationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{chatId}/messages")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Negotiation response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.NegotiationChatResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid message or offer", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active role or participant ownership required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conversation state prevents messaging", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<Map<String, Object>> send(@PathVariable String chatId, @RequestHeader(value = "X-Active-Role", defaultValue = "BUYER") String role, @RequestBody SendMessageRequest request, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, role);
        return ResponseEntity.ok(negotiationChatService.send(user, role, chatId, request));
    }

    @PostMapping("/{chatId}/offers/{offerId}/respond")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Negotiation response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.NegotiationChatResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid offer response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated session required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active role or participant ownership required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation or offer not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Offer or conversation state prevents response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<Map<String, Object>> respond(@PathVariable String chatId, @PathVariable String offerId, @RequestHeader(value = "X-Active-Role", defaultValue = "BUYER") String role, @RequestBody RespondOfferRequest request, Authentication authentication) {
        UserEntity user = requireUser(authentication);
        requireRole(authentication, role);
        return ResponseEntity.ok(negotiationChatService.respond(user, role, chatId, offerId, request));
    }

    private void requireRole(Authentication authentication, String requestedRole) {
        String role = requestedRole == null ? "BUYER" : requestedRole.trim().toUpperCase(java.util.Locale.ROOT);
        boolean allowed = authentication != null && authentication.getAuthorities() != null
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equalsIgnoreCase(authority.getAuthority()));
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The active session is not authorized for " + role + " bargaining actions");
        }
    }

    private UserEntity requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "An authenticated session is required to use bargaining chat");
        }
        return user;
    }

    public record OpenChatRequest(String productId, BigDecimal startingOfferPrice, String openingMessage) {}
    public record SendMessageRequest(String text, BigDecimal offerPrice) {}
    public record RespondOfferRequest(String action, BigDecimal counterPrice) {}
}
