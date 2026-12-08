package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationDirectoryServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerApplicationDirectoryService service;

    @Test
    void listBindsNormalizedStatusAndEscapedSearchTermWithBoundedNewestFirstQuery() {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());

        assertTrue(service.list(" Alice%_ ", " submitted ").isEmpty());

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).query(sql.capture(), any(RowMapper.class), args.capture());
        assertTrue(sql.getValue().contains("STATUS=?"));
        assertTrue(sql.getValue().contains("LOWER(OWNER_NAME) LIKE ?"));
        assertTrue(sql.getValue().contains("ORDER BY UPDATED_AT DESC FETCH FIRST 200 ROWS ONLY"));
        assertEquals("SUBMITTED", args.getValue()[0]);
        assertEquals("%alice\\%\\_%", args.getValue()[1]);
        assertEquals(args.getValue()[1], args.getValue()[2]);
        assertEquals(args.getValue()[1], args.getValue()[3]);
    }

    @Test
    void unfilteredDirectoryDoesNotAddStatusOrSearchPredicates() {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());

        service.list(null, null);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).query(sql.capture(), any(RowMapper.class), args.capture());
        assertFalse(sql.getValue().contains("STATUS=?"));
        assertFalse(sql.getValue().contains("LOWER(OWNER_NAME) LIKE ?"));
        assertEquals(0, args.getValue().length);
    }
}
