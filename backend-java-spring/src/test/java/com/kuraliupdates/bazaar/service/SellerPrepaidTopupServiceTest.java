package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPrepaidTopupServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private SellerBillingInvoiceService invoiceService;
    @Mock private SellerCreditPolicyService creditPolicy;
    @InjectMocks private SellerPrepaidTopupService service;

    @Test
    void sellerSubmissionCreatesPendingTopupWithoutCreditingWallet() {
        Map<String, Object> result = service.submit("seller-1", new BigDecimal("125.456"),
                "upi", " UTR123456 ", "  Proof attached  ");

        assertEquals("PENDING", result.get("status"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PREPAID_TOPUPS"),
                any(), eq("seller-1"), eq(new BigDecimal("125.46")), eq("UPI"), eq("UTR123456"),
                eq("Proof attached"), any());
        verifyNoInteractions(invoiceService, creditPolicy);
    }

    @Test
    void duplicateTransactionReferenceReturnsConflict() {
        when(jdbc.update(anyString(), any(Object[].class))).thenThrow(new DuplicateKeyException("duplicate"));

        assertThrows(ApiException.class, () -> service.submit("seller-1", BigDecimal.TEN,
                "UPI", "UTR123456", null));

        verifyNoInteractions(invoiceService, creditPolicy);
    }

    @Test
    void verifyDecisionCreditsLedgerThenAllocatesAndRecordsCreditPolicy() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                "TOPUP_ID", "topup-1", "SELLER_ID", "seller-1",
                "AMOUNT", new BigDecimal("100.00"), "STATUS", "PENDING"));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.decide("topup-1", "verify", null, "admin");

        assertEquals("VERIFIED", result.get("status"));
        assertEquals(true, result.get("prepaidCredited"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PREPAID_LEDGER"), any(Object[].class));
        verify(invoiceService).allocateSellerPrepaid("seller-1");
        verify(creditPolicy).recordTopupVerified("seller-1", "topup-1");
    }

    @Test
    void rejectRequiresReasonAndNeverCreditsPrepaidLedger() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                "TOPUP_ID", "topup-1", "SELLER_ID", "seller-1",
                "AMOUNT", new BigDecimal("100.00"), "STATUS", "PENDING"));

        assertThrows(ApiException.class, () -> service.decide("topup-1", "REJECT", " ", "admin"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verifyNoInteractions(invoiceService, creditPolicy);
    }
}
