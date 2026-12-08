package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPrepaidTopupProofServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPrepaidTopupProofService service;

    @Test
    void validPdfProofIsHashBoundToAuthenticatedSellerAndPendingTopup() {
        byte[] bytes = "%PDF-1.7 test proof".getBytes(StandardCharsets.US_ASCII);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);

        var result = service.upload("topup-1", "seller-1", "../bank proof.pdf", "application/pdf",
                Base64.getEncoder().encodeToString(bytes));

        assertEquals("UPLOADED", result.get("status"));
        assertEquals(bytes.length, result.get("size"));
        verify(jdbc).queryForObject(contains("SELLER_ID=? AND STATUS='PENDING'"), eq(Integer.class),
                eq("topup-1"), eq("seller-1"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PREPAID_TOPUP_PROOFS"),
                any(), eq("topup-1"), eq("seller-1"), eq(".._bank_proof.pdf"), eq("application/pdf"),
                eq(bytes.length), anyString(), eq(bytes), any(), eq("seller-1"));
    }

    @Test
    void rejectsInvalidSignatureAndOversizedOrMalformedBase64BeforeDatabaseAccess() {
        assertThrows(ApiException.class, () -> service.upload("topup-1", "seller-1", "proof.pdf",
                "application/pdf", Base64.getEncoder().encodeToString("not a pdf".getBytes(StandardCharsets.UTF_8))));
        assertThrows(ApiException.class, () -> service.upload("topup-1", "seller-1", "proof.pdf",
                "application/pdf", "%%%"));
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        assertThrows(ApiException.class, () -> service.upload("topup-1", "seller-1", "proof.pdf",
                "application/pdf", Base64.getEncoder().encodeToString(oversized)));

        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsProofWhenTopupIsNotOwnedAndPending() {
        byte[] bytes = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);

        assertThrows(ApiException.class, () -> service.upload("topup-1", "seller-1", "proof.pdf",
                "application/pdf", Base64.getEncoder().encodeToString(bytes)));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
