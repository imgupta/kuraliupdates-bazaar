package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderReadServiceTest {
    @Mock private OrderRepository orders;
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private AdminOrderReadService service;

    @Test
    void listUsesRepositoryAndReturnsEmptyWhenNoOrdersExist() {
        when(orders.findAll()).thenReturn(List.of());

        assertTrue(service.list("buyer", "PLACED").isEmpty());

        verify(orders).findAll();
        verifyNoInteractions(jdbc);
    }

    @Test
    void historyChecksOrderExistenceBeforeReadingEvents() {
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(mock(OrderEntity.class)));

        assertNotNull(service.history("ORDER-1"));

        verify(orders).findById("ORDER-1");
        verify(jdbc).queryForList(startsWith("SELECT EVENT_TYPE"), any(Object[].class));
    }

    @Test
    void notesAndRefundListsUseOrderScopedParameterizedQueries() {
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(mock(OrderEntity.class)));

        assertNotNull(service.notes("ORDER-1"));
        assertNotNull(service.refunds("ORDER-1"));

        verify(jdbc).queryForList(startsWith("SELECT NOTE_ID"), any(Object[].class));
        verify(jdbc).queryForList(startsWith("SELECT REFUND_ID"), any(Object[].class));
    }

    @Test
    void missingOrderPreventsHistoryNotesAndRefundReads() {
        when(orders.findById("MISSING")).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> service.history("MISSING"));
        assertThrows(ResponseStatusException.class, () -> service.notes("MISSING"));
        assertThrows(ResponseStatusException.class, () -> service.refunds("MISSING"));

        verify(orders, times(3)).findById("MISSING");
        verifyNoInteractions(jdbc);
    }
}
