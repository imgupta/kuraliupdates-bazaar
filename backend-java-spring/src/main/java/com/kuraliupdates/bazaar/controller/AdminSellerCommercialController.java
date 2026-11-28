package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/sellers")
public class AdminSellerCommercialController {
    private final JdbcTemplate jdbc;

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
                || (request.pricingModel().equalsIgnoreCase("SUBSCRIPTION") && request.monthlyFee().compareTo(BigDecimal.ZERO)<=0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"Choose a valid seller plan, commission (0–100%) and non-negative monthly fee");
        }
        Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",Integer.class,sellerId);
        if(exists==null || exists==0) throw new ApiException(HttpStatus.NOT_FOUND,"Seller not found");
        String actor=authentication==null?"unknown":authentication.getName();
        jdbc.update("""
            MERGE INTO SELLER_COMMERCIAL_TERMS t
            USING (SELECT ? SELLER_ID FROM DUAL) s ON (t.SELLER_ID=s.SELLER_ID)
            WHEN MATCHED THEN UPDATE SET t.PRICING_MODEL=?,t.COMMISSION_RATE=?,t.MONTHLY_FEE=?,t.EFFECTIVE_FROM=?,t.UPDATED_BY=?,t.UPDATED_AT=?
            WHEN NOT MATCHED THEN INSERT (SELLER_ID,PRICING_MODEL,COMMISSION_RATE,MONTHLY_FEE,EFFECTIVE_FROM,UPDATED_BY,UPDATED_AT)
            VALUES (?,?,?,?,?,?,?)
            """,sellerId,request.pricingModel().toUpperCase(),request.commissionRate(),request.monthlyFee(),
                request.effectiveFrom()==null?LocalDate.now():request.effectiveFrom(),actor,LocalDateTime.now(),
                sellerId,request.pricingModel().toUpperCase(),request.commissionRate(),request.monthlyFee(),
                request.effectiveFrom()==null?LocalDate.now():request.effectiveFrom(),actor,LocalDateTime.now());
        return Map.of("sellerId",sellerId,"pricingModel",request.pricingModel().toUpperCase(),
                "commissionRate",request.commissionRate(),"monthlyFee",request.monthlyFee(),
                "effectiveFrom",request.effectiveFrom()==null?LocalDate.now():request.effectiveFrom());
    }

    private void requireAdmin(Authentication authentication) {
        if(authentication==null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN,"Administrator access is required");
        }
    }
    public record CommercialTermsRequest(String pricingModel, BigDecimal commissionRate,
                                         BigDecimal monthlyFee, LocalDate effectiveFrom) {}
}
