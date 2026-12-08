package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPrepaidTopupReviewServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPrepaidTopupReviewService service;

    @Test
    void adminRequestInfoTransitionsOnlyPendingOrResubmittedTopups() {
        when(jdbc.update(contains("REVIEW_STATE='INFO_REQUESTED'"), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.requestInfo("topup-1", "  Upload clearer proof  ", "admin@example.test");

        assertEquals("INFO_REQUESTED", result.get("reviewState"));
        verify(jdbc).update(contains("WHERE TOPUP_ID=? AND STATUS='PENDING' AND REVIEW_STATE IN ('PENDING','RESUBMITTED')"),
                eq("Upload clearer proof"), eq("admin@example.test"), any(), eq("topup-1"));
    }

    @Test
    void sellerResubmissionIsScopedToSellerAndInformationRequestedState() {
        when(jdbc.update(contains("REVIEW_STATE='RESUBMITTED'"), any(Object[].class))).thenReturn(1);

        Map<String, Object> result = service.resubmit("topup-1", "seller-1", "  Updated bank reference  ");

        assertEquals("RESUBMITTED", result.get("reviewState"));
        verify(jdbc).update(contains("SELLER_ID=? AND STATUS='PENDING' AND REVIEW_STATE='INFO_REQUESTED'"),
                eq("Updated bank reference"), any(), eq("topup-1"), eq("seller-1"));
    }

    @Test
    void blankNotesAndInvalidStateTransitionsAreRejected() {
        assertThrows(ApiException.class, () -> service.requestInfo("topup-1", " ", "admin"));
        assertThrows(ApiException.class, () -> service.resubmit("topup-1", "seller-1", null));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        assertThrows(ApiException.class, () -> service.requestInfo("topup-1", "Need proof", "admin"));
        assertThrows(ApiException.class, () -> service.resubmit("topup-1", "seller-1", "New details"));
    }
}
