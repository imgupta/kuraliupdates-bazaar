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
class SellerApplicationReviewServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerApplicationReviewService service;

    @Test
    void rejectsAssignmentToInactiveAdministrator() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1, 0);
        ApiException error = assertThrows(ApiException.class, () -> service.assign("APP-1", "inactive", "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(jdbc, never()).update(startsWith("UPDATE SELLER_APPLICATIONS"), any(), any(), any());
    }

    @Test
    void rejectsVerificationOfQuarantinedDocument() {
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class)))
                .thenReturn(List.of("PENDING"));
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-1", "VERIFIED", null, "admin"));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(startsWith("UPDATE SELLER_APPLICATION_DOCUMENTS"), any(), any(), any(), any());
    }

    @Test
    void requiresReasonWhenRejectingDocument() {
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-1", "REJECTED", "  ", "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(jdbc);
    }

    @Test
    void returnsNotFoundForDocumentOutsideRequestedApplication() {
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());
        ApiException error = assertThrows(ApiException.class,
                () -> service.reviewDocument("APP-1", "DOC-OTHER", "REJECTED", "Fix this", "admin"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }
}
