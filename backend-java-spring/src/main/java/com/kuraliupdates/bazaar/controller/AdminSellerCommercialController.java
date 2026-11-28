package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerSubscriptionBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/sellers")
public class AdminSellerCommercialController {
    private final JdbcTemplate jdbc;
    private final SellerSubscriptionBillingService subscriptionBilling;

    @PutMapping("/{sellerId}/commercial-terms")
    public Map<String,Object> updateTerms(@PathVariable String sellerId,
            @RequestBody CommercialTermsRequest request, Authentication authentication) {
        requireAdmin(authentication);
        if (request == null || request.pricingModel() == null
                || !Set.of("COMMISSION","SUBSCRIPTION","HYBRID").contains(request.pricingModel().toUpperCase())
                || request.commissionRate() == null || request.monthlyFee() == null
                || request.commissionRate().compareTo(BigDecimal.ZERO)<0
                || request.commissionRate().compareTo(new BigDecimal("100"))>0
                || request.monthlyFee().compareTo(BigDecimal.ZERO)<0
                || (request.pricingModel().equalsIgnoreCase("SUBSCRIPTION") && request.monthlyFee().compareTo(BigDecimal.ZERO)<=0)
                || (request.pricingModel().equalsIgnoreCase("HYBRID")
                    && (request.monthlyFee().compareTo(BigDecimal.ZERO)<=0
                        || request.commissionRate().compareTo(BigDecimal.ZERO)<=0))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"Choose a valid seller plan, commission (0–100%) and non-negative monthly fee");
        }
        Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",Integer.class,sellerId);
        if(exists==null || exists==0) throw new ApiException(HttpStatus.NOT_FOUND,"Seller not found");
        String actor=authentication==null?"unknown":authentication.getName();
        LocalDate effectiveFrom=request.effectiveFrom()==null?LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")):request.effectiveFrom();
        jdbc.update("""
            MERGE INTO SELLER_COMMERCIAL_TERMS t
            USING (SELECT ? SELLER_ID, ? EFFECTIVE_FROM FROM DUAL) s
              ON (t.SELLER_ID=s.SELLER_ID AND t.EFFECTIVE_FROM=s.EFFECTIVE_FROM)
            WHEN MATCHED THEN UPDATE SET t.PRICING_MODEL=?,t.COMMISSION_RATE=?,t.MONTHLY_FEE=?,t.UPDATED_BY=?,t.UPDATED_AT=?
            WHEN NOT MATCHED THEN INSERT (TERM_ID,SELLER_ID,PRICING_MODEL,COMMISSION_RATE,MONTHLY_FEE,EFFECTIVE_FROM,UPDATED_BY,UPDATED_AT)
            VALUES (?,?,?,?,?,?,?,?)
            """,sellerId,java.sql.Date.valueOf(effectiveFrom),request.pricingModel().toUpperCase(),
                request.commissionRate(),request.monthlyFee(),actor,LocalDateTime.now(),
                "term-"+java.util.UUID.randomUUID(),sellerId,request.pricingModel().toUpperCase(),
                request.commissionRate(),request.monthlyFee(),java.sql.Date.valueOf(effectiveFrom),actor,LocalDateTime.now());
        return Map.of("sellerId",sellerId,"pricingModel",request.pricingModel().toUpperCase(),
                "commissionRate",request.commissionRate(),"monthlyFee",request.monthlyFee(),
                "effectiveFrom",effectiveFrom);
    }


    @PostMapping("/subscription-invoices/generate")
    public Map<String,Object> generateSubscriptionInvoices(
            @RequestParam(required=false) LocalDate periodStart, Authentication authentication) {
        requireAdmin(authentication);
        LocalDate period=periodStart==null?LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")):periodStart;
        int created=subscriptionBilling.generateInvoices(period);
        return Map.of("periodStart",period.withDayOfMonth(1),"invoicesCreated",created,
                "message","Subscription invoices created. Sellers pay separately; no funds were collected.");
    }

    @GetMapping("/subscription-invoices")
    public List<Map<String,Object>> subscriptionInvoices(
            @RequestParam(required=false) String sellerId, Authentication authentication) {
        requireAdmin(authentication);
        return subscriptionBilling.invoices(sellerId);
    }

    @PostMapping("/{sellerId}/subscription-invoices/{invoiceId}/record-payment")
    public Map<String,Object> recordSubscriptionPayment(@PathVariable String sellerId,
            @PathVariable String invoiceId, @RequestBody SubscriptionPaymentRequest request,
            Authentication authentication) {
        requireAdmin(authentication);
        if(request==null) throw new ApiException(HttpStatus.BAD_REQUEST,"Payment proof is required");
        try {
            return subscriptionBilling.recordExternalPayment(sellerId,invoiceId,
                    request.method(),request.reference(),authentication.getName());
        } catch(IllegalArgumentException | IllegalStateException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST,ex.getMessage());
        } catch(org.springframework.dao.DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT,"This payment reference has already been recorded");
        }
    }

    public record SubscriptionPaymentRequest(String method,String reference) {}

    private void requireAdmin(Authentication authentication) {
        if(authentication==null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN,"Administrator access is required");
        }
    }
    public record CommercialTermsRequest(String pricingModel, BigDecimal commissionRate,
                                         BigDecimal monthlyFee, LocalDate effectiveFrom) {}
}
