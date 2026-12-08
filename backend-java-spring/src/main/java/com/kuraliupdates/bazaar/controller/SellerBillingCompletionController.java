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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBillingCompletionController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final JdbcTemplate jdbc;
    private final SellerBillingInstructionsService instructionsService;
    private final SellerPrepaidTopupReviewService topupReviewService;
    private final SellerPrepaidAdjustmentService prepaidAdjustmentService;
    private final SellerPrepaidTopupProofService topupProofService;
    private final SellerBillingCreditNoteService creditNoteService;

    @GetMapping("/sellers/me/billing/payment-instructions")
    public List<Map<String,Object>> sellerInstructions(@RequestHeader(value="Authorization",required=false) String auth) {
        currentSeller(auth);
        return instructionsService.activeInstructions();
    }

    @PutMapping("/admin/seller-billing/payment-instructions")
    @Transactional
    public Map<String, Object> saveInstructions(@RequestBody InstructionRequest request, Authentication actor) {
        requireAdmin(actor);
        return instructionsService.save(request == null ? null : request.method(),
                request == null ? null : request.label(), request == null ? null : request.payeeName(),
                request == null ? null : request.upiId(), request == null ? null : request.bankName(),
                request == null ? null : request.maskedAccount(), request == null ? null : request.ifsc(),
                request == null ? null : request.text(), request == null ? null : request.active(), actor.getName());
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/proof")
    @Transactional
    public Map<String, Object> uploadProof(@RequestHeader(value = "Authorization", required = false) String auth,
                                           @PathVariable String topupId, @RequestBody ProofRequest request) {
        SellerEntity seller = currentSeller(auth);
        return topupProofService.upload(topupId, seller.getSellerId(),
                request == null ? null : request.fileName(), request == null ? null : request.contentType(),
                request == null ? null : request.contentBase64());
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/request-info")
    public Map<String, Object> requestInfo(@PathVariable String topupId, @RequestBody NoteRequest request,
                                           Authentication actor) {
        requireAdmin(actor);
        return topupReviewService.requestInfo(topupId, request == null ? null : request.note(), actor.getName());
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/resubmit")
    public Map<String, Object> resubmit(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @PathVariable String topupId, @RequestBody NoteRequest request) {
        SellerEntity seller = currentSeller(auth);
        return topupReviewService.resubmit(topupId, seller.getSellerId(), request == null ? null : request.note());
    }

    @PostMapping("/admin/seller-billing/sellers/{sellerId}/adjustments")
    @Transactional
    public Map<String, Object> adjustment(@PathVariable String sellerId, @RequestBody AdjustmentRequest request,
                                          Authentication actor) {
        requireAdmin(actor);
        return prepaidAdjustmentService.create(sellerId, request == null ? null : request.direction(),
                request == null ? null : request.amount(), request == null ? null : request.reason(), actor.getName());
    }

    @PostMapping("/admin/seller-billing/invoices/{invoiceId}/credit-notes")
    @Transactional
    public Map<String, Object> creditNote(@PathVariable String invoiceId,
                                          @RequestBody CreditNoteRequest request, Authentication actor) {
        requireAdmin(actor);
        return creditNoteService.issue(invoiceId, request == null ? null : request.amount(),
                request == null ? null : request.reason(),
                request == null ? null : request.idempotencyKey(), actor.getName());
    }

    private SellerEntity currentSeller(String auth) {
        String token=auth!=null&&auth.startsWith("Bearer ")?auth.substring(7).trim():null;
        UserEntity user=authService.requireUser(token);
        if(!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) throw new ApiException(HttpStatus.FORBIDDEN,"An active seller session is required");
        return sellers.findByUserId(user.getUserId()).orElseThrow(()->new ApiException(HttpStatus.FORBIDDEN,"Seller profile required"));
    }
    private void requireAdmin(Authentication a) {
        if(a==null||!a.isAuthenticated()||a.getAuthorities().stream().noneMatch(x->"ROLE_ADMIN".equals(x.getAuthority())))
            throw new ApiException(HttpStatus.FORBIDDEN,"Administrator access is required");
    }
    private BigDecimal amount(String sql,String id) { BigDecimal n=jdbc.queryForObject(sql,BigDecimal.class,id); return n==null?BigDecimal.ZERO:n; }
    private static boolean blank(String s) { return s==null||s.isBlank(); }
    private static ApiException bad(String m) { return new ApiException(HttpStatus.BAD_REQUEST,m); }
    public record InstructionRequest(String method,String label,String payeeName,String upiId,String bankName,String maskedAccount,String ifsc,String text,Boolean active) {}
    public record ProofRequest(String fileName,String contentType,String contentBase64) {}
    public record NoteRequest(String note) {}
    public record AdjustmentRequest(String direction,BigDecimal amount,String reason) {}
    public record CreditNoteRequest(BigDecimal amount,String reason,String idempotencyKey) {}
}
