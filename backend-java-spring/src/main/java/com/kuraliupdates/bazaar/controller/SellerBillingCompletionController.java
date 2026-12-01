package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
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
    private static final int MAX_PROOF_BYTES=5*1024*1024;
    private final AuthService authService;
    private final SellerRepository sellers;
    private final JdbcTemplate jdbc;

    @GetMapping("/sellers/me/billing/payment-instructions")
    public List<Map<String,Object>> sellerInstructions(@RequestHeader(value="Authorization",required=false) String auth) {
        currentSeller(auth);
        return jdbc.queryForList("SELECT INSTRUCTION_ID,PAYMENT_METHOD,DISPLAY_LABEL,PAYEE_NAME,UPI_ID,BANK_NAME,ACCOUNT_NUMBER_MASKED,IFSC,INSTRUCTION_TEXT FROM SELLER_BILLING_PAYMENT_INSTRUCTIONS WHERE ACTIVE=1 ORDER BY PAYMENT_METHOD");
    }

    @PutMapping("/admin/seller-billing/payment-instructions")
    @Transactional
    public Map<String,Object> saveInstructions(@RequestBody InstructionRequest r,Authentication actor) {
        requireAdmin(actor);
        if(r==null || blank(r.method()) || !Set.of("UPI","BANK_TRANSFER").contains(r.method().toUpperCase(Locale.ROOT))
                || blank(r.label()) || blank(r.payeeName()) || blank(r.text()))
            throw bad("Payment method, label, payee and instructions are required");
        String method=r.method().toUpperCase(Locale.ROOT);
        if("UPI".equals(method)&&blank(r.upiId())) throw bad("Verified UPI ID is required");
        if("BANK_TRANSFER".equals(method)&&(blank(r.bankName())||blank(r.maskedAccount())||blank(r.ifsc())))
            throw bad("Bank name, masked account and IFSC are required");
        jdbc.update("UPDATE SELLER_BILLING_PAYMENT_INSTRUCTIONS SET ACTIVE=0,UPDATED_BY=?,UPDATED_AT=? WHERE PAYMENT_METHOD=? AND ACTIVE=1",
                actor.getName(),LocalDateTime.now(),method);
        String id="ins-"+UUID.randomUUID();
        jdbc.update("""
            INSERT INTO SELLER_BILLING_PAYMENT_INSTRUCTIONS
            (INSTRUCTION_ID,PAYMENT_METHOD,DISPLAY_LABEL,PAYEE_NAME,UPI_ID,BANK_NAME,ACCOUNT_NUMBER_MASKED,IFSC,INSTRUCTION_TEXT,ACTIVE,UPDATED_BY,UPDATED_AT)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,method,r.label().trim(),r.payeeName().trim(),nil(r.upiId()),nil(r.bankName()),nil(r.maskedAccount()),nil(r.ifsc()),
                r.text().trim(),Boolean.TRUE.equals(r.active())?1:0,actor.getName(),LocalDateTime.now());
        return Map.of("instructionId",id,"active",Boolean.TRUE.equals(r.active()));
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/proof")
    @Transactional
    public Map<String,Object> uploadProof(@RequestHeader(value="Authorization",required=false) String auth,
            @PathVariable String topupId,@RequestBody ProofRequest r) {
        SellerEntity seller=currentSeller(auth);
        if(r==null||blank(r.fileName())||blank(r.contentType())||r.contentBase64()==null) throw bad("Select a payment proof file");
        byte[] bytes;
        try { bytes=Base64.getDecoder().decode(r.contentBase64()); } catch(IllegalArgumentException ex) { throw bad("Invalid base64 file content"); }
        if(bytes.length==0||bytes.length>MAX_PROOF_BYTES) throw bad("Proof must be between 1 byte and 5 MiB");
        String type=r.contentType().toLowerCase(Locale.ROOT);
        if(!Set.of("application/pdf","image/jpeg","image/png").contains(type)||!signature(bytes,type)) throw bad("Only valid PDF, JPEG or PNG proof files are accepted");
        Integer owned=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=? AND SELLER_ID=? AND STATUS='PENDING'",Integer.class,topupId,seller.getSellerId());
        if(owned==null||owned==0) throw new ApiException(HttpStatus.NOT_FOUND,"Pending top-up not found");
        try {
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String id="proof-"+UUID.randomUUID();
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_TOPUP_PROOFS
                (PROOF_ID,TOPUP_ID,SELLER_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,FILE_BYTES,UPLOADED_AT,UPLOADED_BY)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """,id,topupId,seller.getSellerId(),safeName(r.fileName()),type,bytes.length,hash,bytes,LocalDateTime.now(),seller.getSellerId());
            return Map.of("proofId",id,"sha256",hash,"size",bytes.length,"status","UPLOADED");
        } catch(Exception ex) { throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,"Unable to store payment proof"); }
    }

    @PostMapping("/admin/seller-billing/topups/{topupId}/request-info")
    public Map<String,Object> requestInfo(@PathVariable String topupId,@RequestBody NoteRequest r,Authentication actor) {
        requireAdmin(actor); if(r==null||blank(r.note())) throw bad("Information request note is required");
        int n=jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET REVIEW_STATE='INFO_REQUESTED',INFO_REQUEST_NOTE=?,INFO_REQUESTED_BY=?,INFO_REQUESTED_AT=?
            WHERE TOPUP_ID=? AND STATUS='PENDING' AND REVIEW_STATE IN ('PENDING','RESUBMITTED')
            """,r.note().trim(),actor.getName(),LocalDateTime.now(),topupId);
        if(n!=1) throw new ApiException(HttpStatus.CONFLICT,"Top-up is not awaiting review");
        return Map.of("topupId",topupId,"reviewState","INFO_REQUESTED");
    }

    @PostMapping("/sellers/me/prepaid-topups/{topupId}/resubmit")
    public Map<String,Object> resubmit(@RequestHeader(value="Authorization",required=false) String auth,
            @PathVariable String topupId,@RequestBody NoteRequest r) {
        SellerEntity seller=currentSeller(auth); if(r==null||blank(r.note())) throw bad("Provide the requested information");
        int n=jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET REVIEW_STATE='RESUBMITTED',SELLER_NOTE=?,RESUBMITTED_AT=?,INFO_REQUEST_NOTE=NULL
            WHERE TOPUP_ID=? AND SELLER_ID=? AND STATUS='PENDING' AND REVIEW_STATE='INFO_REQUESTED'
            """,r.note().trim(),LocalDateTime.now(),topupId,seller.getSellerId());
        if(n!=1) throw new ApiException(HttpStatus.CONFLICT,"Top-up is not waiting for seller information");
        return Map.of("topupId",topupId,"reviewState","RESUBMITTED");
    }

    @PostMapping("/admin/seller-billing/sellers/{sellerId}/adjustments")
    @Transactional
    public Map<String,Object> adjustment(@PathVariable String sellerId,@RequestBody AdjustmentRequest r,Authentication actor) {
        requireAdmin(actor);
        if(r==null||r.amount()==null||r.amount().signum()<=0||r.amount().compareTo(new BigDecimal("1000000"))>0
                ||blank(r.direction())||!Set.of("CREDIT","DEBIT").contains(r.direction().toUpperCase(Locale.ROOT))||blank(r.reason()))
            throw bad("Direction, positive amount and reason are required");
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",String.class,sellerId);
        BigDecimal credits=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='CREDIT'",sellerId);
        BigDecimal debits=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='DEBIT'",sellerId);
        String direction=r.direction().toUpperCase(Locale.ROOT); BigDecimal value=r.amount().setScale(2,java.math.RoundingMode.HALF_UP);
        if("DEBIT".equals(direction)&&debits.add(value).compareTo(credits)>0) throw new ApiException(HttpStatus.CONFLICT,"Adjustment would make prepaid balance negative");
        String entry="pre-"+UUID.randomUUID(),id="adj-"+UUID.randomUUID();
        jdbc.update("INSERT INTO SELLER_PREPAID_LEDGER (ENTRY_ID,SELLER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY) VALUES (?,?,?,?,?,?,?,?)",
            entry,sellerId,direction,value,"ADJUSTMENT:"+id,"Admin adjustment: "+r.reason().trim(),LocalDateTime.now(),actor.getName());
        jdbc.update("INSERT INTO SELLER_BILLING_ADJUSTMENTS (ADJUSTMENT_ID,SELLER_ID,ENTRY_ID,DIRECTION,AMOUNT,REASON,ADMIN_ACTOR,CREATED_AT) VALUES (?,?,?,?,?,?,?,?)",
            id,sellerId,entry,direction,value,r.reason().trim(),actor.getName(),LocalDateTime.now());
        return Map.of("adjustmentId",id,"entryId",entry,"direction",direction,"amount",value);
    }

    @PostMapping("/admin/seller-billing/invoices/{invoiceId}/credit-notes")
    @Transactional
    public Map<String,Object> creditNote(@PathVariable String invoiceId,@RequestBody CreditNoteRequest r,Authentication actor) {
        requireAdmin(actor);
        if(r==null||r.amount()==null||r.amount().signum()<=0||r.amount().compareTo(new BigDecimal("1000000"))>0
                ||blank(r.reason())||r.reason().trim().length()>500||blank(r.idempotencyKey())||r.idempotencyKey().trim().length()<16
                ||r.idempotencyKey().trim().length()>100)
            throw bad("Positive amount, reason and a 16–100 character idempotency key are required");
        Map<String,Object> owner;
        try { owner=jdbc.queryForMap("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?",invoiceId); }
        catch(org.springframework.dao.EmptyResultDataAccessException ex) { throw new ApiException(HttpStatus.NOT_FOUND,"Invoice not found"); }
        String sellerId=String.valueOf(owner.get("SELLER_ID"));
        // Keep lock order consistent with invoice generation/prepaid allocation: seller, then invoice.
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",String.class,sellerId);
        Map<String,Object> invoice=jdbc.queryForMap(
            "SELECT SELLER_ID,TOTAL_AMOUNT,PAID_AMOUNT FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE",
            invoiceId,sellerId);
        BigDecimal value=r.amount().setScale(2,java.math.RoundingMode.HALF_UP);
        if(value.signum()<=0) throw bad("Credit note amount must be at least ₹0.01");
        String canonical=invoiceId+"|"+actor.getName()+"|"+r.idempotencyKey().trim();
        String id;
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            id="cn-"+HexFormat.of().formatHex(digest).substring(0,40);
        } catch(Exception ex) { throw new IllegalStateException("Unable to create credit note idempotency key",ex); }
        List<Map<String,Object>> replay=jdbc.queryForList(
            "SELECT CREDIT_NOTE_ID,INVOICE_ID,AMOUNT,REASON,STATUS FROM SELLER_BILLING_CREDIT_NOTES WHERE CREDIT_NOTE_ID=?",id);
        if(!replay.isEmpty()) {
            Map<String,Object> prior=replay.get(0);
            if(!invoiceId.equals(String.valueOf(prior.get("INVOICE_ID")))
                    ||value.compareTo((BigDecimal)prior.get("AMOUNT"))!=0
                    ||!r.reason().trim().equals(String.valueOf(prior.get("REASON"))))
                throw new ApiException(HttpStatus.CONFLICT,"This idempotency key was already used with different credit note details");
            BigDecimal restored=amount(
                "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE ENTRY_TYPE='CREDIT' AND SELLER_ID=? AND REFERENCE_ID LIKE 'CREDIT_NOTE:"+id+":%'",sellerId);
            BigDecimal creditTotal=amount(
                "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_CREDIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'",invoiceId);
            BigDecimal debitTotal=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'",invoiceId);
            BigDecimal outstanding=((BigDecimal)invoice.get("TOTAL_AMOUNT"))
                .subtract((BigDecimal)invoice.get("PAID_AMOUNT")).subtract(creditTotal).add(debitTotal).max(BigDecimal.ZERO);
            return Map.of("creditNoteId",id,"invoiceId",invoiceId,"amount",value,"prepaidRestored",restored,
                "outstandingAmount",outstanding,"status","ISSUED","idempotentReplay",true,
                "message","Credit note already recorded; no second prepaid restoration was created.");
        }
        BigDecimal issuedBefore=amount(
            "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_CREDIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'",invoiceId);
        BigDecimal total=(BigDecimal)invoice.get("TOTAL_AMOUNT");
        BigDecimal debitTotal=amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'",invoiceId);
        BigDecimal remaining=total.add(debitTotal).subtract(issuedBefore).max(BigDecimal.ZERO);
        if(value.compareTo(remaining)>0) throw new ApiException(HttpStatus.CONFLICT,"Credit note exceeds remaining invoice value");
        jdbc.update("INSERT INTO SELLER_BILLING_CREDIT_NOTES (CREDIT_NOTE_ID,INVOICE_ID,SELLER_ID,AMOUNT,REASON,ADMIN_ACTOR,CREATED_AT,STATUS) VALUES (?,?,?,?,?,?,?,'ISSUED')",
            id,invoiceId,sellerId,value,r.reason().trim(),actor.getName(),LocalDateTime.now());

        BigDecimal restoreRemaining=value;
        BigDecimal restoredTotal=BigDecimal.ZERO;
        List<Map<String,Object>> allocations=jdbc.queryForList("""
            SELECT A.ALLOCATION_ID,A.AMOUNT,
                   NVL((SELECT SUM(L.AMOUNT) FROM SELLER_PREPAID_LEDGER L
                        WHERE L.ENTRY_TYPE='CREDIT' AND L.REFERENCE_ID LIKE 'CREDIT_NOTE:%:'||A.ALLOCATION_ID),0) RESTORED_AMOUNT
            FROM SELLER_BILLING_ALLOCATIONS A
            WHERE A.INVOICE_ID=? AND A.SELLER_ID=?
            ORDER BY A.CREATED_AT DESC,A.ALLOCATION_ID DESC
            """,invoiceId,sellerId);
        for(Map<String,Object> allocation:allocations) {
            if(restoreRemaining.signum()<=0) break;
            BigDecimal allocated=(BigDecimal)allocation.get("AMOUNT");
            BigDecimal alreadyRestored=(BigDecimal)allocation.get("RESTORED_AMOUNT");
            BigDecimal restorable=allocated.subtract(alreadyRestored).max(BigDecimal.ZERO);
            BigDecimal restore=restoreRemaining.min(restorable).setScale(2,java.math.RoundingMode.HALF_UP);
            if(restore.signum()<=0) continue;
            String allocationId=String.valueOf(allocation.get("ALLOCATION_ID"));
            String entryId="pre-"+UUID.randomUUID();
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_LEDGER
                (ENTRY_ID,SELLER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY)
                VALUES (?,?,'CREDIT',?,?,?,?,'SYSTEM')
                """,entryId,sellerId,restore,"CREDIT_NOTE:"+id+":"+allocationId,
                "Prepaid restored against credit note "+id,LocalDateTime.now());
            restoredTotal=restoredTotal.add(restore);
            restoreRemaining=restoreRemaining.subtract(restore);
        }

        BigDecimal paidBefore=(BigDecimal)invoice.get("PAID_AMOUNT");
        BigDecimal paidAfter=paidBefore.subtract(restoredTotal).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal creditsAfter=issuedBefore.add(value);
        String status=paidAfter.add(creditsAfter).compareTo(total.add(debitTotal))>=0?"PAID"
            :paidAfter.signum()>0?"PARTIALLY_PAID":"ISSUED";
        jdbc.update("UPDATE SELLER_BILLING_INVOICES SET PAID_AMOUNT=?,STATUS=? WHERE INVOICE_ID=?",
            paidAfter,status,invoiceId);
        BigDecimal outstanding=total.subtract(paidAfter).subtract(creditsAfter).add(debitTotal).max(BigDecimal.ZERO);
        return Map.of("creditNoteId",id,"invoiceId",invoiceId,"amount",value,"prepaidRestored",restoredTotal,
            "outstandingAmount",outstanding,"status","ISSUED","idempotentReplay",false,
            "message","Credit note recorded separately; original invoice remains immutable. Allocated prepaid was restored through linked credit ledger entries.");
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
    private static String nil(String s) { return blank(s)?null:s.trim(); }
    private static String safeName(String s) { String v=s.replaceAll("[^A-Za-z0-9._-]","_"); return v.length()>180?v.substring(v.length()-180):v; }
    private static boolean signature(byte[] b,String t) {
        if("application/pdf".equals(t)) return b.length>5&&b[0]=='%'&&b[1]=='P'&&b[2]=='D'&&b[3]=='F'&&b[4]=='-';
        if("image/png".equals(t)) return b.length>=8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10;
        return b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255;
    }
    private static ApiException bad(String m) { return new ApiException(HttpStatus.BAD_REQUEST,m); }
    public record InstructionRequest(String method,String label,String payeeName,String upiId,String bankName,String maskedAccount,String ifsc,String text,Boolean active) {}
    public record ProofRequest(String fileName,String contentType,String contentBase64) {}
    public record NoteRequest(String note) {}
    public record AdjustmentRequest(String direction,BigDecimal amount,String reason) {}
    public record CreditNoteRequest(BigDecimal amount,String reason,String idempotencyKey) {}
}
