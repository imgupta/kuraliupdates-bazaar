package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerBillingInvoiceService;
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

    @GetMapping("/sellers/me/billing")
    public Map<String,Object> sellerBilling(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        String id=seller.getSellerId();
        BigDecimal prepaidCreditTotal=amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='CREDIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?",id);
        BigDecimal prepaidReceived=amount("""
            SELECT NVL(SUM(L.AMOUNT),0) FROM SELLER_PREPAID_LEDGER L
            JOIN SELLER_PREPAID_TOPUPS T ON T.TOPUP_ID=L.TOPUP_ID
            WHERE L.SELLER_ID=? AND L.ENTRY_TYPE='CREDIT' AND T.STATUS='VERIFIED'
            """,id);
        BigDecimal prepaidRestored=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='CREDIT' AND REFERENCE_ID LIKE 'CREDIT_NOTE:%'",id);
        BigDecimal prepaidConsumed=amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='DEBIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?",id);
        BigDecimal prepaid=prepaidCreditTotal.subtract(prepaidConsumed).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal commission=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_COMMISSION_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE IN ('COMMISSION','REVERSAL')",id);
        BigDecimal subscription=amount("SELECT NVL(SUM(CASE WHEN STATUS='ISSUED' THEN AMOUNT ELSE 0 END),0) FROM SELLER_SUBSCRIPTION_INVOICES WHERE SELLER_ID=?",id);
        BigDecimal platformLedger=amount("""
            SELECT NVL(SUM(L.AMOUNT),0) FROM SELLER_COMMISSION_LEDGER L
            WHERE L.SELLER_ID=? AND NOT EXISTS (
              SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
              WHERE X.SOURCE_ID=L.LEDGER_ID AND X.SOURCE_TYPE=CASE L.ENTRY_TYPE WHEN 'REVERSAL' THEN 'COMMISSION_REVERSAL' ELSE 'COMMISSION' END)
            """,id);
        BigDecimal platformFees=amount("""
            SELECT NVL(SUM(C.AMOUNT),0) FROM SELLER_ORDER_CHARGES C
            WHERE C.SELLER_ID=? AND NOT EXISTS (
              SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X WHERE X.SOURCE_TYPE='PLATFORM_FEE' AND X.SOURCE_ID=C.CHARGE_ID)
            """,id);
        BigDecimal invoiceDue=amount("""
            SELECT NVL(SUM(I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL(CN.CREDIT_AMOUNT,0)),0)
            FROM SELLER_BILLING_INVOICES I
            LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) CREDIT_AMOUNT FROM SELLER_BILLING_CREDIT_NOTES
                       WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) CN ON CN.INVOICE_ID=I.INVOICE_ID
            WHERE I.SELLER_ID=? AND I.STATUS IN ('ISSUED','PARTIALLY_PAID')
            """,id);
        BigDecimal grossDue=platformLedger.add(platformFees).add(subscription).add(invoiceDue).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal outstanding=grossDue.subtract(prepaid).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal available=prepaid.subtract(platformLedger.add(platformFees)).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        List<Map<String,Object>> charges=jdbc.queryForList("""
            SELECT L.LEDGER_ID,L.ORDER_ID,L.ENTRY_TYPE,L.BASIS_AMOUNT,L.RATE,L.AMOUNT,L.DESCRIPTION,L.CREATED_AT,
                   O.SUBTOTAL,O.DELIVERY_FEE,O.TOTAL_AMOUNT,O.PAYMENT_STATUS
            FROM SELLER_COMMISSION_LEDGER L LEFT JOIN ORDERS O ON O.ORDER_ID=L.ORDER_ID
            WHERE L.SELLER_ID=? AND L.ORDER_ID IS NOT NULL AND L.ENTRY_TYPE IN ('COMMISSION','REVERSAL') ORDER BY L.CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """,id);
        charges.addAll(jdbc.queryForList("""
            SELECT CHARGE_ID AS LEDGER_ID,ORDER_ID,CHARGE_TYPE AS ENTRY_TYPE,BASIS_AMOUNT,
                   CASE WHEN FEE_MODEL='PERCENTAGE' THEN RATE ELSE NULL END AS RATE,
                   AMOUNT,DESCRIPTION,CREATED_AT
            FROM SELLER_ORDER_CHARGES
            WHERE SELLER_ID=? ORDER BY CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """,id));
        List<Map<String,Object>> topups=jdbc.queryForList("""
            SELECT TOPUP_ID,AMOUNT,PAYMENT_METHOD,PAYMENT_REFERENCE,STATUS,SELLER_NOTE,REVIEW_NOTE,SUBMITTED_AT,REVIEWED_AT
            FROM SELLER_PREPAID_TOPUPS WHERE SELLER_ID=? ORDER BY SUBMITTED_AT DESC FETCH FIRST 30 ROWS ONLY
            """,id);
        List<Map<String,Object>> credits=jdbc.queryForList("""
            SELECT ENTRY_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT
            FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? ORDER BY CREATED_AT DESC FETCH FIRST 50 ROWS ONLY
            """,id);
        return Map.ofEntries(
                Map.entry("sellerId",id),Map.entry("currency","INR"),Map.entry("prepaidBalance",prepaid),
                Map.entry("prepaidReceived",prepaidReceived),Map.entry("prepaidCreditTotal",prepaidCreditTotal),Map.entry("prepaidRestored",prepaidRestored),Map.entry("prepaidConsumed",prepaidConsumed),
                Map.entry("availableCredit",available),Map.entry("outstandingAmount",outstanding),
                Map.entry("commissionNet",commission),Map.entry("subscriptionOutstanding",subscription),Map.entry("grossDue",grossDue),
                Map.entry("orderCharges",charges),Map.entry("topups",topups),Map.entry("prepaidLedger",credits),Map.entry("invoices",invoiceService.sellerInvoices(id)),
                Map.entry("platformFeeStatus",jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PLATFORM_FEE_RULES WHERE SELLER_ID=? AND ACTIVE=1 AND EFFECTIVE_FROM<=?",Integer.class,id,java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Kolkata"))))>0?"CONFIGURED":"NOT_CONFIGURED"),
                Map.entry("notice","Delivery fees shown on customer orders are not seller charges. Only verified seller commercial ledger entries are included."));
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
                   NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                   (I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)) OUTSTANDING_AMOUNT,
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
    @Transactional
    public Map<String,Object> configurePlatformFee(@PathVariable String sellerId,
            @RequestBody PlatformFeeRequest request,Authentication authentication) {
        requireAdmin(authentication);
        if(request==null || request.model()==null || !Set.of("FIXED","PERCENTAGE").contains(request.model().toUpperCase(Locale.ROOT))
                || request.value()==null || request.value().compareTo(BigDecimal.ZERO)<0
                || request.value().compareTo(new BigDecimal("1000000"))>0
                || ("PERCENTAGE".equalsIgnoreCase(request.model()) && request.value().compareTo(new BigDecimal("100"))>0)
                || request.changeReason()==null || request.changeReason().isBlank()
                || request.evidenceReference()==null || request.evidenceReference().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"Provide a valid fee proposal, change reason and evidence reference");
        }
        Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",Integer.class,sellerId);
        if(exists==null || exists==0) throw new ApiException(HttpStatus.NOT_FOUND,"Seller not found");
        LocalDate effective=request.effectiveFrom()==null?LocalDate.now(ZoneId.of("Asia/Kolkata")):request.effectiveFrom();
        Integer duplicate=jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PLATFORM_FEE_RULES WHERE SELLER_ID=? AND EFFECTIVE_FROM=?",
                Integer.class,sellerId,java.sql.Date.valueOf(effective));
        if(duplicate!=null && duplicate>0) {
            throw new ApiException(HttpStatus.CONFLICT,"A seller platform-fee rule already exists for this effective date; create a new effective-dated draft");
        }
        String actor=authentication.getName();
        String ruleId="fee-"+UUID.randomUUID();
        LocalDateTime now=LocalDateTime.now();
        jdbc.update("""
            INSERT INTO SELLER_PLATFORM_FEE_RULES
            (RULE_ID,SELLER_ID,FEE_MODEL,FEE_VALUE,EFFECTIVE_FROM,ACTIVE,UPDATED_BY,UPDATED_AT,
             APPROVED,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE)
            VALUES (?,?,?,?,?,0,?,?,0,'DRAFT',?,?)
            """,ruleId,sellerId,request.model().toUpperCase(Locale.ROOT),request.value(),
                java.sql.Date.valueOf(effective),actor,now,request.changeReason().trim(),request.evidenceReference().trim());
        jdbc.update("""
            INSERT INTO FINANCIAL_CONFIGURATION_AUDIT
            (AUDIT_ID,CONFIGURATION_TYPE,CONFIGURATION_ID,ACTION,ACTOR,REASON,EVIDENCE_REFERENCE,SAFE_STATE_JSON,CREATED_AT)
            VALUES (?,?,?,'DRAFT_CREATED',?,?,?,?,?)
            ""","fca-"+UUID.randomUUID(),"SELLER_PLATFORM_FEE",ruleId,actor,
                request.changeReason().trim(),request.evidenceReference().trim(),
                "{\"sellerId\":\""+sellerId+"\",\"feeModel\":\""+request.model().toUpperCase(Locale.ROOT)
                    +"\",\"feeValue\":\""+request.value().toPlainString()+"\",\"effectiveFrom\":\""+effective+"\",\"active\":false}",now);
        return Map.of("sellerId",sellerId,"ruleId",ruleId,"model",request.model().toUpperCase(Locale.ROOT),
                "value",request.value(),"effectiveFrom",effective,"reviewStatus","DRAFT","approved",false,"active",false,
                "notice","Seller platform-fee draft saved. It remains inactive until separately reviewed.");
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
