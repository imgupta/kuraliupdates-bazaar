package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/payment-destinations")
@RequiredArgsConstructor
public class AdminSellerPaymentController {
    private final SellerDirectPaymentService payments;

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminPaymentDestinationRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content)
,
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Unsupported destination status", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<Map<String,Object>>> list(@RequestParam(required=false) String status, Authentication auth) {
        requireAdmin(auth);
        return ResponseEntity.ok(payments.adminDestinations(status));
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderIssueRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content)
,
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Unsupported issue status", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    @GetMapping("/order-issues")
    public ResponseEntity<List<Map<String,Object>>> orderIssues(@RequestParam(required=false) String status, Authentication auth) {
        requireAdmin(auth);
        return ResponseEntity.ok(payments.adminOrderIssues(status));
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminIssueStatusResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller destination or order issue not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))

    })
    @PatchMapping("/order-issues/{issueId}")
    public ResponseEntity<Map<String,Object>> updateIssue(@PathVariable String issueId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "New order-issue status", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminIssueStatusUpdate.class))) @RequestBody Map<String,String> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        if (body == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Issue status is required");
        return ResponseEntity.ok(payments.updateIssueStatus(issueId, body.get("status"), admin.getEmail()));
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminComplaintSuspensionPolicy.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content)

    })
    @GetMapping("/complaint-suspension-policy")
    public ResponseEntity<Map<String,Object>> complaintSuspensionPolicy(Authentication auth) {
        requireAdmin(auth);
        return ResponseEntity.ok(payments.complaintSuspensionPolicy());
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminComplaintSuspensionAuditRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content)

    })
    @GetMapping("/complaint-suspension-policy/history")
    public ResponseEntity<List<Map<String,Object>>> complaintSuspensionPolicyHistory(Authentication auth) {
        requireAdmin(auth);
        return ResponseEntity.ok(payments.complaintSuspensionPolicyHistory());
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminComplaintSuspensionPolicy.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
,
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Complaint suspension policy is not initialized", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    @PutMapping("/complaint-suspension-policy")
    public ResponseEntity<Map<String,Object>> updateComplaintSuspensionPolicy(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Complaint suspension threshold", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.ComplaintSuspensionPolicyUpdate.class))) @RequestBody Map<String,Object> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        Integer threshold = requiredInteger(body, "threshold");
        return ResponseEntity.ok(payments.updateComplaintSuspensionPolicy(threshold, admin.getEmail()));
    }

    private boolean requiredBoolean(Map<String,Object> body, String field) {
        Object value = body == null ? null : body.get(field);
        if (!(value instanceof Boolean flag)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, field + " must be a Boolean");
        }
        return flag;
    }

    private Integer requiredInteger(Map<String,Object> body, String field) {
        Object value = body == null ? null : body.get(field);
        if (!(value instanceof Number number)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, field + " must be a whole number");
        }
        try {
            return new java.math.BigDecimal(number.toString()).intValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, field + " must be a whole number");
        }
    }

    private UserEntity requireAdmin(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity admin)
                || auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                        .noneMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a)))
            throw new ApiException(HttpStatus.FORBIDDEN, "An active admin session is required");
        return admin;
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerCodSettingRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content)

    })
    @GetMapping("/cod-settings")
    public ResponseEntity<List<Map<String,Object>>> codSettings(Authentication auth) {
        requireAdmin(auth);
        return ResponseEntity.ok(payments.codSettings());
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerCodUpdateResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller destination or order issue not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))

    })
    @PutMapping("/{sellerId}/cod")
    public ResponseEntity<Map<String,Object>> updateCod(@PathVariable String sellerId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Enable or disable seller cash-on-delivery", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerCodSettingUpdate.class))) @RequestBody Map<String,Object> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        boolean enabled = requiredBoolean(body, "enabled");
        return ResponseEntity.ok(payments.updateCodEnabled(sellerId, enabled, admin.getEmail()));
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPaymentDestinationView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller destination or order issue not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
,
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Only verified destinations can be activated", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    @PutMapping("/{sellerId}/activation")
    public ResponseEntity<Map<String,Object>> setActivation(@PathVariable String sellerId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Activate or deactivate seller payment destination", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerPaymentDestinationActivation.class))) @RequestBody Map<String,Object> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        boolean active = requiredBoolean(body, "active");
        return ResponseEntity.ok(payments.setDestinationActive(sellerId, active, admin.getEmail()));
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful administrator response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPaymentDestinationView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator session required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller destination or order issue not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))

    })
    @PostMapping("/{sellerId}/review")
    public ResponseEntity<Map<String,Object>> review(@PathVariable String sellerId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Review seller payment destination", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerPaymentDestinationReview.class))) @RequestBody Map<String,Object> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        boolean approve = requiredBoolean(body, "approve");
        boolean activate = requiredBoolean(body, "activate");
        Object rawReason = body.get("reason");
        if (!(rawReason instanceof String reason) || reason.isBlank() || reason.trim().length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A review reason of 1–500 characters is required");
        }
        if (!approve && activate) throw new ApiException(HttpStatus.BAD_REQUEST, "A rejected destination cannot be activated");
        return ResponseEntity.ok(payments.reviewDestination(sellerId, approve, activate, reason.trim(), admin.getEmail()));
    }
}
