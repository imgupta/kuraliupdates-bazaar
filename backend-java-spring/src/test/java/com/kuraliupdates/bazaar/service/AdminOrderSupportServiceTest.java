package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderSupportServiceTest {
    @Mock private OrderRepository orders;
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private AdminOrderSupportService service;

    @Test
    void internalNoteAndAuditEventAreWrittenForExistingOrder() {
        OrderEntity order = mock(OrderEntity.class);
        UserEntity actor = mock(UserEntity.class);
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(order));
        when(order.getOrderId()).thenReturn("ORDER-1");
        when(actor.getEmail()).thenReturn("admin@example.test");

        Map<String, Object> result = service.addInternalNote("ORDER-1", Map.of("note", "  Call buyer  "), actor);

        assertEquals("Call buyer", result.get("note"));
        assertEquals("admin@example.test", result.get("createdBy"));
        verify(jdbc).update(startsWith("INSERT INTO ADMIN_ORDER_NOTES"), any(), eq("ORDER-1"),
                eq("Call buyer"), eq("admin@example.test"), any());
        verify(jdbc).update(startsWith("INSERT INTO ADMIN_ORDER_EVENTS"), any(), eq("ORDER-1"),
                eq("INTERNAL_NOTE_ADDED"), eq("Internal support note added"), eq("admin@example.test"), any());
    }

    @Test
    void internalNoteRejectsBlankOrOversizedTextBeforeWriting() {
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(mock(OrderEntity.class)));

        assertThrows(ResponseStatusException.class,
                () -> service.addInternalNote("ORDER-1", Map.of("note", "  "), mock(UserEntity.class)));
        assertThrows(ResponseStatusException.class,
                () -> service.addInternalNote("ORDER-1", Map.of("note", "x".repeat(2001)), mock(UserEntity.class)));

        verifyNoInteractions(jdbc);
    }

    @Test
    void internalNoteRequiresExistingOrder() {
        when(orders.findById("MISSING")).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> service.addInternalNote("MISSING", Map.of("note", "Call buyer"), mock(UserEntity.class)));

        verifyNoInteractions(jdbc);
    }
}
