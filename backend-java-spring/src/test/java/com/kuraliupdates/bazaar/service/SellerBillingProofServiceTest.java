package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerBillingProofServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerBillingProofService service;

    @Test
    void listsOnlyMetadataAfterConfirmingTopupExists() {
        List<Map<String,Object>> expected = List.of(Map.of("PROOF_ID", "PROOF-1"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(expected);

        assertEquals(expected, service.listProofs("TOPUP-1"));
        verify(jdbc).queryForList(contains("FILE_SHA256"), any(Object[].class));
    }

    @Test
    void rejectsMissingTopup() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);

        ApiException error = assertThrows(ApiException.class, () -> service.listProofs("MISSING"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).queryForList(anyString(), any(Object[].class));
    }

    @Test
    void loadsProofOnlyForTheRequestedTopupAndProofPair() {
        byte[] bytes = new byte[]{1, 2, 3};
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(
                Map.of("FILE_NAME", "proof image.png", "CONTENT_TYPE", "image/png", "FILE_BYTES", bytes));

        Map<String,Object> loaded = service.loadProof("TOPUP-1", "PROOF-1");

        assertEquals("proof_image.png", loaded.get("fileName"));
        assertEquals("image/png", loaded.get("contentType"));
        assertArrayEquals(bytes, (byte[]) loaded.get("bytes"));
        verify(jdbc).queryForMap(contains("WHERE TOPUP_ID=? AND PROOF_ID=?"), any(Object[].class));
    }

    @Test
    void returnsNotFoundWhenProofDoesNotBelongToTheRequestedTopup() {
        when(jdbc.queryForMap(anyString(), any(Object[].class)))
                .thenThrow(new org.springframework.dao.EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.loadProof("TOPUP-1", "OTHER-PROOF"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }
}
