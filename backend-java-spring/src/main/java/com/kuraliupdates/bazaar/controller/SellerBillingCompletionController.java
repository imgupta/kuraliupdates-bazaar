package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerBillingInstructionsService;
import com.kuraliupdates.bazaar.service.SellerPrepaidTopupReviewService;
import com.kuraliupdates.bazaar.service.SellerPrepaidAdjustmentService;
import com.kuraliupdates.bazaar.service.SellerPrepaidTopupProofService;
import com.kuraliupdates.bazaar.service.SellerBillingCreditNoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBillingCompletionController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final SellerBillingInstructionsService instructionsService;
    private final SellerPrepaidTopupReviewService topupReviewService;
    private final SellerPrepaidAdjustmentService prepaidAdjustmentService;
    private final SellerPrepaidTopupProofService topupProofService;
    private final SellerBillingCreditNoteService creditNoteService;

    @GetMapping("/sellers/me/billing/payment-instructions")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Active seller payment instructions with masked bank account details", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingPaymentInstructionView.class))))
    public List<Map<String,Object>> sellerInstructions(@RequestHeader(value="Authorization",required=false) String auth) {
        currentSeller(auth);
        return instructionsService.activeInstructions();
    }

    @PutMapping("/admin/seller-billing/payment-instructions")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Saved seller payment instruction", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingPaymentInstructionSaveResult.class)))
    public Map<String, Object> saveInstructions(@RequestBody InstructionRequest request, Authentication actor) {
        UserEntity admin = requireAdmin(actor);
        return instructionsService.save(request == null ? null : request.method(),
                request == null ? null : request.label(), request == null ? null : request.payeeName(),
                request == null ? null : request.upiId(), request == null ? null : request.bankName(),
                request == null ? null : request.maskedAccount(), request == null ? null : request.ifsc(),
                request == null ? null : request.text(), request == null ? null : request.active(), admin.getUserId());
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/proof")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Uploaded top-up payment proof metadata", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupProofResult.class)))
    public Map<String, Object> uploadProof(@RequestHeader(value = "Authorization", required = false) String auth,
                                           @PathVariable String topupId, @RequestBody ProofRequest request) {
        SellerEntity seller = currentSeller(auth);
        return topupProofService.upload(topupId, seller.getSellerId(),
                request == null ? null : request.fileName(), request == null ? null : request.contentType(),
                request == null ? null : request.contentBase64());
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/request-info")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Top-up clarification request state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupReviewStateResult.class)))
    public Map<String, Object> requestInfo(@PathVariable String topupId, @RequestBody NoteRequest request,
                                           Authentication actor) {
        UserEntity admin = requireAdmin(actor);
        return topupReviewService.requestInfo(topupId, request == null ? null : request.note(), admin.getUserId());
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/resubmit")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller top-up clarification resubmission state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupReviewStateResult.class)))
    public Map<String, Object> resubmit(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @PathVariable String topupId, @RequestBody NoteRequest request) {
        SellerEntity seller = currentSeller(auth);
        return topupReviewService.resubmit(topupId, seller.getSellerId(), request == null ? null : request.note());
    }

    @PostMapping("/admin/seller-billing/sellers/{sellerId}/adjustments")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Admin prepaid credit/debit adjustment", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidAdjustmentResult.class)))
    public Map<String, Object> adjustment(@PathVariable String sellerId, @RequestBody AdjustmentRequest request,
                                          Authentication actor) {
        UserEntity admin = requireAdmin(actor);
        return prepaidAdjustmentService.create(sellerId, request == null ? null : request.direction(),
                request == null ? null : request.amount(), request == null ? null : request.reason(), admin.getUserId());
    }

    @PostMapping("/admin/seller-billing/invoices/{invoiceId}/credit-notes")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Issued credit note and prepaid restoration result", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingCreditNoteResult.class)))
    public Map<String, Object> creditNote(@PathVariable String invoiceId,
                                          @RequestBody CreditNoteRequest request, Authentication actor) {
        UserEntity admin = requireAdmin(actor);
        return creditNoteService.issue(invoiceId, request == null ? null : request.amount(),
                request == null ? null : request.reason(),
                request == null ? null : request.idempotencyKey(), admin.getUserId());
    }

    private SellerEntity currentSeller(String auth) {
        String token=auth!=null&&auth.startsWith("Bearer ")?auth.substring(7).trim():null;
        UserEntity user=authService.requireUser(token);
        if(!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) throw new ApiException(HttpStatus.FORBIDDEN,"An active seller session is required");
        return sellers.findByUserId(user.getUserId()).orElseThrow(()->new ApiException(HttpStatus.FORBIDDEN,"Seller profile required"));
    }
    private UserEntity requireAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream()
                .noneMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
        if (!(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator identity is unavailable");
        }
        return user;
    }
    public record InstructionRequest(String method,String label,String payeeName,String upiId,String bankName,String maskedAccount,String ifsc,String text,Boolean active) {}
    public record ProofRequest(String fileName,String contentType,String contentBase64) {}
    public record NoteRequest(String note) {}
    public record AdjustmentRequest(String direction,BigDecimal amount,String reason) {}
    public record CreditNoteRequest(BigDecimal amount,String reason,String idempotencyKey) {}
}
