package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerPrepaidTopupDirectoryServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerPrepaidTopupDirectoryService service;

    @Test
    void unfilteredDirectoryKeepsPendingFirstOrdering() {
        List<Map<String, Object>> rows = List.of(Map.of("TOPUP_ID", "topup-1"));
        when(jdbc.queryForList(contains("ORDER BY CASE T.STATUS"))).thenReturn(rows);

        assertEquals(rows, service.list(null));
        verify(jdbc).queryForList(contains("ORDER BY CASE T.STATUS"));
    }

    @Test
    void filteredDirectoryNormalizesSupportedStatusAndBindsIt() {
        when(jdbc.queryForList(contains("WHERE T.STATUS=?"), eq("VERIFIED"))).thenReturn(List.of());

        assertTrue(service.list("verified").isEmpty());

        verify(jdbc).queryForList(contains("WHERE T.STATUS=?"), eq("VERIFIED"));
    }

    @Test
    void unsupportedStatusIsRejectedBeforeQuery() {
        assertThrows(ApiException.class, () -> service.list("processing"));
        verifyNoInteractions(jdbc);
    }
}
