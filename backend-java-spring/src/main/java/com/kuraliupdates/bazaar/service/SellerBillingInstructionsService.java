package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerBillingInstructionsService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> activeInstructions() {
        return jdbc.queryForList("SELECT INSTRUCTION_ID,PAYMENT_METHOD,DISPLAY_LABEL,PAYEE_NAME,UPI_ID,BANK_NAME,ACCOUNT_NUMBER_MASKED,IFSC,INSTRUCTION_TEXT FROM SELLER_BILLING_PAYMENT_INSTRUCTIONS WHERE ACTIVE=1 ORDER BY PAYMENT_METHOD");
    }

    @Transactional
    public Map<String, Object> save(String methodValue, String label, String payeeName, String upiId,
                                    String bankName, String maskedAccount, String ifsc, String text,
                                    Boolean active, String actor) {
        if (blank(methodValue) || !Set.of("UPI", "BANK_TRANSFER").contains(methodValue.toUpperCase(Locale.ROOT))
                || blank(label) || blank(payeeName) || blank(text)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment method, label, payee and instructions are required");
        }
        String method = methodValue.toUpperCase(Locale.ROOT);
        if ("UPI".equals(method) && blank(upiId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Verified UPI ID is required");
        }
        if ("BANK_TRANSFER".equals(method) && (blank(bankName) || blank(maskedAccount) || blank(ifsc))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bank name, masked account and IFSC are required");
        }
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("UPDATE SELLER_BILLING_PAYMENT_INSTRUCTIONS SET ACTIVE=0,UPDATED_BY=?,UPDATED_AT=? WHERE PAYMENT_METHOD=? AND ACTIVE=1",
                actor, now, method);
        String id = "ins-" + UUID.randomUUID();
        jdbc.update("""
                INSERT INTO SELLER_BILLING_PAYMENT_INSTRUCTIONS
                (INSTRUCTION_ID,PAYMENT_METHOD,DISPLAY_LABEL,PAYEE_NAME,UPI_ID,BANK_NAME,ACCOUNT_NUMBER_MASKED,IFSC,INSTRUCTION_TEXT,ACTIVE,UPDATED_BY,UPDATED_AT)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, method, label.trim(), payeeName.trim(), nil(upiId), nil(bankName), nil(maskedAccount), nil(ifsc),
                text.trim(), Boolean.TRUE.equals(active) ? 1 : 0, actor, now);
        return Map.of("instructionId", id, "active", Boolean.TRUE.equals(active));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String nil(String value) {
        return blank(value) ? null : value.trim();
    }
}
