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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBillingController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final JdbcTemplate jdbc;
    private final SellerBillingInvoiceService invoiceService;
    private final AdminFinancialConfigurationService financialConfiguration;
    private final com.kuraliupdates.bazaar.service.SellerCreditPolicyService sellerCreditPolicyService;
    private final SellerBillingSummaryService billingSummaryService;
    private final SellerPrepaidTopupDirectoryService topupDirectoryService;
    private final SellerPrepaidTopupService topupService;

    @GetMapping("/sellers/me/billing")
    public Map<String, Object> sellerBilling(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return billingSummaryService.sellerBilling(seller.getSellerId());
    }

    @PostMapping("/sellers/me/prepaid-topups")
    @Transactional
    public Map<String, Object> submitTopup(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @RequestBody TopupRequest request) {
        SellerEntity seller = currentSeller(authorization);
        return topupService.submit(seller.getSellerId(), request == null ? null : request.amount(),
                request == null ? null : request.method(), request == null ? null : request.reference(),
                request == null ? null : request.note());
    }

    @GetMapping("/admin/seller-billing/topups")
    public List<Map<String, Object>> adminTopups(@RequestParam(required = false) String status,
                                                 Authentication authentication) {
        requireAdmin(authentication);
        return topupDirectoryService.list(status);
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/decision")
    @Transactional
    public Map<String, Object> decideTopup(@PathVariable String topupId, @RequestBody TopupDecision request,
                                           Authentication authentication) {
        requireAdmin(authentication);
        return topupService.decide(topupId, request == null ? null : request.decision(),
                request == null ? null : request.note(), authentication.getName());
    }

    @GetMapping("/sellers/me/billing/invoices")
    public List<Map<String,Object>> sellerInvoices(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return invoiceService.sellerInvoices(seller.getSellerId());
    }

    @GetMapping("/sellers/me/billing/invoices/{invoiceId}")
    public Map<String,Object> sellerInvoiceDetail(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        List<Map<String,Object>> lines=invoiceService.invoiceLines(invoiceId,seller.getSellerId());
        if(lines.isEmpty()) {
            Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?",Integer.class,invoiceId,seller.getSellerId());
            if(exists==null || exists==0) throw new ApiException(HttpStatus.NOT_FOUND,"Invoice not found");
        }
        Map<String,Object> invoice=jdbc.queryForMap("""
            SELECT I.INVOICE_ID,I.PERIOD_START,I.PERIOD_END,I.SUBTOTAL,I.TAX_AMOUNT,I.TOTAL_AMOUNT,I.PAID_AMOUNT,
                   I.DOCUMENT_TYPE,I.TAX_STATUS,I.STATUTORY_ENABLED,I.ISSUER_TYPE,
                   NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                   NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                        WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0) DEBIT_NOTE_AMOUNT,
                   GREATEST(0,(I.TOTAL_AMOUNT-I.PAID_AMOUNT
                       -NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                             WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)
                       +NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                             WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0))) OUTSTANDING_AMOUNT,
                   I.STATUS,I.DUE_DATE,I.ISSUED_AT
            FROM SELLER_BILLING_INVOICES I WHERE I.INVOICE_ID=? AND I.SELLER_ID=?
            """,invoiceId,seller.getSellerId());
        return Map.of("invoice",invoice,"lines",lines);
    }


    @GetMapping("/sellers/me/billing/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> downloadInvoicePdf(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        try {
            byte[] pdf=invoiceService.renderInvoicePdf(invoiceId,seller.getSellerId());
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=kuraliupdates-"+invoiceId+".pdf")
                    .body(pdf);
        } catch(IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND,ex.getMessage());
        }
    }

    @PostMapping("/admin/seller-billing/invoices/generate")
    public Map<String,Object> generateInvoices(@RequestParam LocalDate periodStart,Authentication authentication) {
        requireAdmin(authentication);
        try { return invoiceService.generateMonthly(periodStart); }
        catch(IllegalArgumentException ex) { throw new ApiException(HttpStatus.BAD_REQUEST,ex.getMessage()); }
    }

    @PutMapping("/admin/seller-billing/sellers/{sellerId}/platform-fee")
    public Map<String,Object> configurePlatformFee(@PathVariable String sellerId,
            @RequestBody PlatformFeeRequest request, Authentication authentication) {
        requireAdmin(authentication);
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seller platform-fee proposal is required");
        }
        return financialConfiguration.createSellerPlatformFeeRule(sellerId, request.model(), request.value(),
                request.effectiveFrom(), request.changeReason(), request.evidenceReference(), authentication);
    }

    private BigDecimal amount(String sql,String sellerId) {
        BigDecimal value=jdbc.queryForObject(sql,BigDecimal.class,sellerId);
        return value==null?BigDecimal.ZERO:value.setScale(2,java.math.RoundingMode.HALF_UP);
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
