package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerBillingInvoiceService;
import com.kuraliupdates.bazaar.service.AdminFinancialConfigurationService;
import com.kuraliupdates.bazaar.service.SellerBillingSummaryService;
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

    @GetMapping("/sellers/me/billing")
    public Map<String, Object> sellerBilling(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return billingSummaryService.sellerBilling(seller.getSellerId());
    }

    @PostMapping("/sellers/me/prepaid-topups")
    @Transactional
    public Map<String,Object> submitTopup(@RequestHeader(value="Authorization", required=false) String authorization,
            @RequestBody TopupRequest request) {
        SellerEntity seller=currentSeller(authorization);
        if(request==null || request.amount()==null || request.amount().compareTo(new BigDecimal("1"))<0
                || request.amount().compareTo(new BigDecimal("1000000"))>0
                || request.method()==null || !Set.of("UPI","BANK_TRANSFER").contains(request.method().toUpperCase(Locale.ROOT))
                || request.reference()==null || !request.reference().trim().matches("[A-Za-z0-9._/-]{6,100}"))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Enter an amount (₹1–₹10,00,000), payment method and valid UTR/transaction reference");
        String id="topup-"+UUID.randomUUID();
        try {
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_TOPUPS
                (TOPUP_ID,SELLER_ID,AMOUNT,PAYMENT_METHOD,PAYMENT_REFERENCE,STATUS,SELLER_NOTE,SUBMITTED_AT)
                VALUES (?,?,?,?,?,'PENDING',?,?)
                """,id,seller.getSellerId(),request.amount().setScale(2,java.math.RoundingMode.HALF_UP),
                    request.method().toUpperCase(Locale.ROOT),request.reference().trim(),
                    request.note()==null?null:request.note().trim(),LocalDateTime.now());
        } catch(org.springframework.dao.DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT,"This transaction reference has already been submitted");
        }
        return Map.of("topupId",id,"status","PENDING","message","Top-up submitted for admin verification. It is not added to your prepaid balance until verified.");
    }

    @GetMapping("/admin/seller-billing/topups")
    public List<Map<String,Object>> adminTopups(@RequestParam(required=false) String status, Authentication authentication) {
        requireAdmin(authentication);
        if(status==null || status.isBlank()) return jdbc.queryForList("""
            SELECT T.TOPUP_ID,T.SELLER_ID,S.STORE_NAME,T.AMOUNT,T.PAYMENT_METHOD,T.PAYMENT_REFERENCE,
                   T.STATUS,T.SELLER_NOTE,T.REVIEW_NOTE,T.REVIEW_STATE,T.INFO_REQUEST_NOTE,T.SUBMITTED_AT
            FROM SELLER_PREPAID_TOPUPS T JOIN SELLERS S ON S.SELLER_ID=T.SELLER_ID
            ORDER BY CASE T.STATUS WHEN 'PENDING' THEN 0 ELSE 1 END,T.SUBMITTED_AT
            """);
        if(!Set.of("PENDING","VERIFIED","REJECTED").contains(status.toUpperCase(Locale.ROOT)))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid top-up status");
        return jdbc.queryForList("""
            SELECT T.TOPUP_ID,T.SELLER_ID,S.STORE_NAME,T.AMOUNT,T.PAYMENT_METHOD,T.PAYMENT_REFERENCE,
                   T.STATUS,T.SELLER_NOTE,T.REVIEW_NOTE,T.REVIEW_STATE,T.INFO_REQUEST_NOTE,T.SUBMITTED_AT
            FROM SELLER_PREPAID_TOPUPS T JOIN SELLERS S ON S.SELLER_ID=T.SELLER_ID
            WHERE T.STATUS=? ORDER BY T.SUBMITTED_AT
            """,status.toUpperCase(Locale.ROOT));
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/decision")
    @Transactional
    public Map<String,Object> decideTopup(@PathVariable String topupId,@RequestBody TopupDecision request,
            Authentication authentication) {
        requireAdmin(authentication);
        if(request==null || request.decision()==null || !Set.of("VERIFY","REJECT").contains(request.decision().toUpperCase(Locale.ROOT)))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Choose VERIFY or REJECT");
        Map<String,Object> row;
        try { row=jdbc.queryForMap("SELECT TOPUP_ID,SELLER_ID,AMOUNT,STATUS FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=? FOR UPDATE",topupId); }
        catch(org.springframework.dao.EmptyResultDataAccessException ex) { throw new ApiException(HttpStatus.NOT_FOUND,"Top-up not found"); }
        if(!"PENDING".equals(String.valueOf(row.get("STATUS")))) throw new ApiException(HttpStatus.CONFLICT,"Only pending top-ups can be reviewed");
        String decision=request.decision().toUpperCase(Locale.ROOT);
        String note=request.note()==null?null:request.note().trim();
        if("REJECT".equals(decision) && (note==null || note.isBlank()))
            throw new ApiException(HttpStatus.BAD_REQUEST,"A rejection reason is required");
        int changed=jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET STATUS=?,REVIEW_NOTE=?,REVIEWED_BY=?,REVIEWED_AT=?
            WHERE TOPUP_ID=? AND STATUS='PENDING'
            """,decision.equals("VERIFY")?"VERIFIED":"REJECTED",note,authentication.getName(),LocalDateTime.now(),topupId);
        if(changed!=1) throw new ApiException(HttpStatus.CONFLICT,"Top-up was already reviewed");
        if("VERIFY".equals(decision)) {
            String reference="TOPUP:"+topupId;
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_LEDGER
                (ENTRY_ID,SELLER_ID,TOPUP_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY)
                VALUES (?,?,?,'CREDIT',?,?,?,?,?)
                ""","pre-"+UUID.randomUUID(),row.get("SELLER_ID"),topupId,row.get("AMOUNT"),reference,
                    "Admin-verified seller prepaid top-up "+topupId,LocalDateTime.now(),authentication.getName());
            invoiceService.allocateSellerPrepaid(String.valueOf(row.get("SELLER_ID")));
            sellerCreditPolicyService.recordTopupVerified(String.valueOf(row.get("SELLER_ID")), topupId);
        }
        return Map.of("topupId",topupId,"status",decision.equals("VERIFY")?"VERIFIED":"REJECTED",
                "prepaidCredited",decision.equals("VERIFY"),"reviewNote",note==null?"":note);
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
