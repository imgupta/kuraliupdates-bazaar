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
    void orderDetailUpdatePersistsAuditEventAndPendingCustomerNoticeTogether() {
        OrderEntity order = mock(OrderEntity.class);
        UserEntity actor = mock(UserEntity.class);
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));
        when(order.getOrderId()).thenReturn("ORDER-1");
        when(order.getBuyerName()).thenReturn("Old Name");
        when(order.getBuyerPhone()).thenReturn("9876543210");
        when(order.getBuyerEmail()).thenReturn("buyer@example.test");
        when(order.getDeliveryAddress()).thenReturn("Old Street");
        when(order.getDeliveryLocality()).thenReturn("Kurali");
        when(order.getStatus()).thenReturn("PLACED");
        when(actor.getUserId()).thenReturn("ADMIN-1");
        when(actor.getEmail()).thenReturn("admin@example.test");
        when(orders.save(order)).thenReturn(order);

        var response = service.updateDetails("ORDER-1", Map.of(
                "buyerName", "New Name", "buyerPhone", "98765-43210",
                "buyerEmail", "BUYER@example.test", "deliveryAddress", "New Street",
                "deliveryLocality", "Kurali"), actor);

        assertEquals("ORDER-1", response.orderId());
        verify(orders).save(order);
        verify(jdbc, times(3)).update(anyString(), any(Object[].class));
    }

    @Test
    void orderDetailUpdateRejectsInvalidPhoneBeforePersistence() {
        OrderEntity order = mock(OrderEntity.class);
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));
        when(order.getBuyerName()).thenReturn("Buyer");
        when(order.getBuyerPhone()).thenReturn("123");
        when(order.getBuyerEmail()).thenReturn("buyer@example.test");
        when(order.getDeliveryAddress()).thenReturn("Street");
        when(order.getDeliveryLocality()).thenReturn("Kurali");

        assertThrows(ResponseStatusException.class, () -> service.updateDetails(
                "ORDER-1", Map.of("buyerName", "Buyer", "buyerPhone", "invalid",
                        "buyerEmail", "buyer@example.test", "deliveryAddress", "Street",
                        "deliveryLocality", "Kurali"), mock(UserEntity.class)));

        verify(orders, never()).save(any());
        verifyNoInteractions(jdbc);
    }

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

    @Test
    void orderDetailUpdateRejectsLongAdversarialPhoneInputWithoutRegexBacktrackingOrPersistence() {
        OrderEntity order = mock(OrderEntity.class);
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));
        when(order.getBuyerName()).thenReturn("Buyer");
        when(order.getBuyerPhone()).thenReturn("9876543210");
        when(order.getBuyerEmail()).thenReturn("buyer@example.test");
        when(order.getDeliveryAddress()).thenReturn("Street");
        when(order.getDeliveryLocality()).thenReturn("Kurali");
        String adversarial = "!@!.".repeat(25_000);

        assertThrows(ResponseStatusException.class, () -> service.updateDetails(
                "ORDER-1", Map.of("buyerName", "Buyer", "buyerPhone", adversarial,
                        "buyerEmail", "buyer@example.test", "deliveryAddress", "Street",
                        "deliveryLocality", "Kurali"), mock(UserEntity.class)));

        verify(orders, never()).save(any());
        verifyNoInteractions(jdbc);
    }

}
