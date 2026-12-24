package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPrepaidAdjustmentServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPrepaidAdjustmentService service;

    @Test
    void creditAdjustmentWritesLedgerAndAdjustmentAuditRows() {
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("seller-1");
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(BigDecimal.ZERO);

        var result = service.create("seller-1", "credit", new BigDecimal("125.456"), "  Opening balance  ", "admin");

        assertEquals("CREDIT", result.get("direction"));
        assertEquals(new BigDecimal("125.46"), result.get("amount"));
        verify(jdbc).update(startsWith("INSERT INTO SELLER_PREPAID_LEDGER"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO SELLER_BILLING_ADJUSTMENTS"), any(Object[].class));
    }

    @Test
    void debitCannotMakePrepaidBalanceNegative() {
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("seller-1");
        when(jdbc.queryForObject(contains("ENTRY_TYPE='CREDIT'"), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(new BigDecimal("100.00"));
        when(jdbc.queryForObject(contains("ENTRY_TYPE='DEBIT'"), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(new BigDecimal("90.00"));

        assertThrows(ApiException.class, () -> service.create("seller-1", "DEBIT",
                new BigDecimal("15.00"), "Correction", "admin"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void rejectsInvalidAdjustmentBeforeDatabaseAccess() {
        assertThrows(ApiException.class, () -> service.create("seller-1", "CASH",
                BigDecimal.TEN, "Invalid", "admin"));
        assertThrows(ApiException.class, () -> service.create("seller-1", "CREDIT",
                new BigDecimal("1000000.01"), "Too large", "admin"));

        verifyNoInteractions(jdbc);
    }
}
