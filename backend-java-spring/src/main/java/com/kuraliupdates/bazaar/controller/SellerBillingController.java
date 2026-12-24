package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerBillingInvoiceService;
import com.kuraliupdates.bazaar.service.AdminFinancialConfigurationService;
import com.kuraliupdates.bazaar.service.SellerBillingSummaryService;
import com.kuraliupdates.bazaar.service.SellerPrepaidTopupDirectoryService;
import com.kuraliupdates.bazaar.service.SellerPrepaidTopupService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBillingController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final SellerBillingInvoiceService invoiceService;
    private final AdminFinancialConfigurationService financialConfiguration;
    private final SellerBillingSummaryService billingSummaryService;
    private final SellerPrepaidTopupDirectoryService topupDirectoryService;
    private final SellerPrepaidTopupService topupService;

    @GetMapping("/sellers/me/billing")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller prepaid balance, charges, ledger, top-ups and invoices", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingSummaryView.class)))
    public Map<String, Object> sellerBilling(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return billingSummaryService.sellerBilling(seller.getSellerId());
    }

    @PostMapping("/sellers/me/prepaid-topups")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Submitted prepaid top-up; no balance is credited until admin verification", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupSubmitResult.class)))
    public Map<String, Object> submitTopup(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @RequestBody TopupRequest request) {
        SellerEntity seller = currentSeller(authorization);
        return topupService.submit(seller.getSellerId(), request == null ? null : request.amount(),
                request == null ? null : request.method(), request == null ? null : request.reference(),
                request == null ? null : request.note());
    }

    @GetMapping("/admin/seller-billing/topups")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Admin prepaid top-up review queue", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupView.class))))
    public List<Map<String, Object>> adminTopups(@RequestParam(required = false) String status,
                                                 Authentication authentication) {
        requireAdmin(authentication);
        return topupDirectoryService.list(status);
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/decision")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Top-up decision and prepaid credit result", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPrepaidTopupDecisionResult.class)))
    public Map<String, Object> decideTopup(@PathVariable String topupId, @RequestBody TopupDecision request,
                                           Authentication authentication) {
        requireAdmin(authentication);
        return topupService.decide(topupId, request == null ? null : request.decision(),
                request == null ? null : request.note(), actorUserId(authentication));
    }

    @GetMapping("/sellers/me/billing/invoices")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller commercial statement invoice summaries", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingInvoiceSummaryView.class))))
    public List<Map<String,Object>> sellerInvoices(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return invoiceService.sellerInvoices(seller.getSellerId());
    }

    @GetMapping("/sellers/me/billing/invoices/{invoiceId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller commercial statement header and source lines", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingInvoiceDetailView.class)))
    public Map<String, Object> sellerInvoiceDetail(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                    @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return invoiceService.sellerInvoiceDetail(invoiceId, seller.getSellerId());
    }

    @GetMapping("/sellers/me/billing/invoices/{invoiceId}/pdf")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller-owned invoice PDF bytes", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = byte[].class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller invoice not found", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<byte[]> downloadInvoicePdf(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        try {
            byte[] pdf=invoiceService.renderInvoicePdf(invoiceId,seller.getSellerId());
            String safeInvoiceId = invoiceId == null ? "invoice" : invoiceId.replaceAll("[^A-Za-z0-9._-]", "_");
            return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            org.springframework.http.ContentDisposition.attachment()
                                    .filename("kuraliupdates-" + safeInvoiceId + ".pdf", StandardCharsets.UTF_8)
                                    .build().toString())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(pdf);
        } catch(IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND,ex.getMessage());
        }
    }

    @PostMapping("/admin/seller-billing/invoices/generate")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Monthly invoice generation counts and identifiers", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerBillingInvoiceGenerationResult.class)))
    public Map<String,Object> generateInvoices(@RequestParam LocalDate periodStart,Authentication authentication) {
        requireAdmin(authentication);
        try { return invoiceService.generateMonthly(periodStart); }
        catch(IllegalArgumentException ex) { throw new ApiException(HttpStatus.BAD_REQUEST,ex.getMessage()); }
    }

    @PutMapping("/admin/seller-billing/sellers/{sellerId}/platform-fee")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created inactive seller platform-fee draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPlatformFeeDraftResult.class)))
    public Map<String,Object> configurePlatformFee(@PathVariable String sellerId,
            @RequestBody PlatformFeeRequest request, Authentication authentication) {
        requireAdmin(authentication);
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seller platform-fee proposal is required");
        }
        return financialConfiguration.createSellerPlatformFeeRule(sellerId, request.model(), request.value(),
                request.effectiveFrom(), request.changeReason(), request.evidenceReference(), authentication);
    }

    private String actorUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)
                || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator session is required");
        }
        return user.getUserId();
    }

    private SellerEntity currentSeller(String authorization) {
        String token=authorization!=null && authorization.startsWith("Bearer ")?authorization.substring(7).trim():null;
        UserEntity user=authService.requireUser(token);
        if(!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) throw new ApiException(HttpStatus.FORBIDDEN,"An active seller session is required");
        return sellers.findByUserId(user.getUserId()).orElseThrow(()->new ApiException(HttpStatus.FORBIDDEN,"Seller profile required"));
    }
    private void requireAdmin(Authentication authentication) {
        if(authentication==null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority())))
            throw new ApiException(HttpStatus.FORBIDDEN,"Administrator access is required");
    }
    public record TopupRequest(BigDecimal amount,String method,String reference,String note) {}
    public record TopupDecision(String decision,String note) {}
    public record PlatformFeeRequest(String model,BigDecimal value,LocalDate effectiveFrom,Boolean active,String changeReason,String evidenceReference) {}
}
