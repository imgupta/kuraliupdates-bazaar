package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerCommercialReadService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> commercialTerms(String sellerId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT PRICING_MODEL,COMMISSION_RATE,MONTHLY_FEE,EFFECTIVE_FROM FROM SELLER_COMMERCIAL_TERMS WHERE SELLER_ID=? AND EFFECTIVE_FROM<=? ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY",
                sellerId, java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Kolkata"))));
        if (rows.isEmpty()) {
            return Map.of("pricingModel", "COMMISSION", "commissionRate", BigDecimal.ZERO,
                    "monthlyFee", BigDecimal.ZERO, "status", "AWAITING_ADMIN_CONFIGURATION");
        }
        Map<String, Object> row = rows.get(0);
        return Map.of("pricingModel", row.get("PRICING_MODEL"), "commissionRate", row.get("COMMISSION_RATE"),
                "monthlyFee", row.get("MONTHLY_FEE"), "effectiveFrom", row.get("EFFECTIVE_FROM"));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> commissionLedger(String sellerId) {
        return jdbc.queryForList(
                "SELECT ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,PERIOD_START,PERIOD_END,CREATED_AT FROM SELLER_COMMISSION_LEDGER WHERE SELLER_ID=? ORDER BY CREATED_AT DESC",
                sellerId);
    }
}
