package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Owns seller commercial-term validation and persistence.
 * Controllers remain responsible for HTTP authentication and request binding.
 */
@Service
@RequiredArgsConstructor
public class SellerCommercialTermsService {
    private static final Set<String> PRICING_MODELS = Set.of("COMMISSION", "SUBSCRIPTION", "HYBRID");
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String, Object> updateTerms(
            String sellerId,
            String pricingModel,
            BigDecimal commissionRate,
            BigDecimal monthlyFee,
            LocalDate requestedEffectiveFrom,
            String actor) {
        String model = pricingModel == null ? "" : pricingModel.trim().toUpperCase();
        if (!PRICING_MODELS.contains(model)
                || commissionRate == null
                || monthlyFee == null
                || commissionRate.compareTo(BigDecimal.ZERO) < 0
                || commissionRate.compareTo(new BigDecimal("100")) > 0
                || monthlyFee.compareTo(BigDecimal.ZERO) < 0
                || ("SUBSCRIPTION".equals(model) && monthlyFee.compareTo(BigDecimal.ZERO) <= 0)
                || ("HYBRID".equals(model)
                    && (monthlyFee.compareTo(BigDecimal.ZERO) <= 0
                        || commissionRate.compareTo(BigDecimal.ZERO) <= 0))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Choose a valid seller plan, commission (0–100%) and non-negative monthly fee");
        }

        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",
                Integer.class,
                sellerId);
        if (exists == null || exists == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Seller not found");
        }

        LocalDate effectiveFrom = requestedEffectiveFrom == null
                ? LocalDate.now(ZoneId.of("Asia/Kolkata"))
                : requestedEffectiveFrom;
        String updatedBy = actor == null || actor.isBlank() ? "unknown" : actor;
        LocalDateTime now = LocalDateTime.now();

        jdbc.update("""
            MERGE INTO SELLER_COMMERCIAL_TERMS t
            USING (SELECT ? SELLER_ID, ? EFFECTIVE_FROM FROM DUAL) s
              ON (t.SELLER_ID=s.SELLER_ID AND t.EFFECTIVE_FROM=s.EFFECTIVE_FROM)
            WHEN MATCHED THEN UPDATE SET t.PRICING_MODEL=?,t.COMMISSION_RATE=?,t.MONTHLY_FEE=?,t.UPDATED_BY=?,t.UPDATED_AT=?
            WHEN NOT MATCHED THEN INSERT (TERM_ID,SELLER_ID,PRICING_MODEL,COMMISSION_RATE,MONTHLY_FEE,EFFECTIVE_FROM,UPDATED_BY,UPDATED_AT)
            VALUES (?,?,?,?,?,?,?,?)
            """,
                sellerId, Date.valueOf(effectiveFrom), model,
                commissionRate, monthlyFee, updatedBy, now,
                "term-" + UUID.randomUUID(), sellerId, model,
                commissionRate, monthlyFee, Date.valueOf(effectiveFrom), updatedBy, now);

        return Map.of(
                "sellerId", sellerId,
                "pricingModel", model,
                "commissionRate", commissionRate,
                "monthlyFee", monthlyFee,
                "effectiveFrom", effectiveFrom);
    }
}
