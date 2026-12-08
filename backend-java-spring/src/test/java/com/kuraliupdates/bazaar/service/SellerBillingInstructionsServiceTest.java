package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerBillingInstructionsServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerBillingInstructionsService service;

    @Test
    void activeInstructionsReturnsOnlyActivePaymentInstructionsInRepositoryOrder() {
        List<Map<String, Object>> rows = List.of(Map.of("INSTRUCTION_ID", "ins-1", "PAYMENT_METHOD", "UPI"));
        when(jdbc.queryForList(contains("WHERE ACTIVE=1"), any(Object[].class))).thenReturn(rows);

        assertEquals(rows, service.activeInstructions());
    }

    @Test
    void saveDeactivatesPreviousMethodBeforeInsertingNewInstruction() {
        Map<String, Object> result = service.save("upi", " UPI ", " Kurali Updates ",
                "merchant@upi", null, null, null, " Pay securely ", true, "admin@example.test");

        assertEquals(true, result.get("active"));
        verify(jdbc).update(startsWith("UPDATE SELLER_BILLING_PAYMENT_INSTRUCTIONS"), eq("admin@example.test"),
                any(), eq("UPI"));
        verify(jdbc).update(startsWith("INSERT INTO SELLER_BILLING_PAYMENT_INSTRUCTIONS"),
                any(), eq("UPI"), eq("UPI"), eq("Kurali Updates"), eq("merchant@upi"),
                isNull(), isNull(), isNull(), eq("Pay securely"), eq(1), eq("admin@example.test"), any());
    }

    @Test
    void saveRejectsInvalidMethodAndMissingMethodSpecificFieldsBeforeWrites() {
        assertThrows(ResponseStatusException.class,
                () -> service.save("CASH", "label", "payee", null, null, null, null, "text", true, "admin"));
        assertThrows(ResponseStatusException.class,
                () -> service.save("UPI", "label", "payee", null, null, null, null, "text", true, "admin"));
        assertThrows(ResponseStatusException.class,
                () -> service.save("BANK_TRANSFER", "label", "payee", null, "bank", null, "IFSC", "text", true, "admin"));

        verifyNoInteractions(jdbc);
    }
}
