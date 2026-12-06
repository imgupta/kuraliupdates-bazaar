package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeliveryChargeAccountingServiceTest {

    @Test
    void configuredPayoutIsAccruedOnceForTheWholeCompletedPersistedRoute() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("WHERE ROUTE_ID=?"), eq(BigDecimal.class), eq("ROUTE-1")))
                .thenReturn(new BigDecimal("50.00"));
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        List<OrderEntity> routeOrders = List.of(configuredDeliveredOrder("ORDER-1", "20.00"),
                configuredDeliveredOrder("ORDER-2", "30.00"));

        BigDecimal payout = service.accrueRoutePayoutAtCompletion(
                routeOrders, "AGENT-1", "ROUTE-1", LocalDateTime.now());

        assertEquals(new BigDecimal("50.00"), payout);
        verify(jdbc).update(contains("INSERT INTO DELIVERY_PAYOUT_LEDGER"), any(Object[].class));
        verify(jdbc).queryForObject(contains("WHERE ROUTE_ID=?"), eq(BigDecimal.class), eq("ROUTE-1"));
    }

    @Test
    void incompleteRouteDoesNotAccrueAnyRiderPayout() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        OrderEntity delivered = configuredDeliveredOrder("ORDER-1", "20.00");
        OrderEntity pending = configuredDeliveredOrder("ORDER-2", "30.00");
        pending.setStatus("PICKED_UP");

        BigDecimal payout = service.accrueRoutePayoutAtCompletion(
                List.of(delivered, pending), "AGENT-1", "ROUTE-1", LocalDateTime.now());

        assertEquals(new BigDecimal("0.00"), payout);
        verifyNoInteractions(jdbc);
    }

    @Test
    void unconfiguredRouteDoesNotInventCommissionOrCreateConfiguredPayout() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        OrderEntity order = configuredDeliveredOrder("ORDER-1", "20.00");
        order.setDeliveryEconomicsStatus("UNCONFIGURED");

        BigDecimal payout = service.accrueRoutePayoutAtCompletion(
                List.of(order), "AGENT-1", "ROUTE-1", LocalDateTime.now());

        org.junit.jupiter.api.Assertions.assertNull(payout);
        verifyNoInteractions(jdbc);
    }

    private OrderEntity configuredDeliveredOrder(String id, String payout) {
        return OrderEntity.builder()
                .orderId(id)
                .status("DELIVERED")
                .deliveryEconomicsStatus("CONFIGURED")
                .sellerDeliveryChargeSnapshot(new BigDecimal("100.00"))
                .kuDeliveryCommissionSnapshot(new BigDecimal("50.00"))
                .riderPayoutAmountSnapshot(new BigDecimal(payout))
                .build();
    }
}
