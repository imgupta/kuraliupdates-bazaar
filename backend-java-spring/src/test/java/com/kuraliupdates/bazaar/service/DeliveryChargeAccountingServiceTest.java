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

    @Test
    void sellerFaultAfterPickupIsPayoutEligibleAndDoesNotAccrueDeliveryCharge() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("WHERE ROUTE_ID=?"), eq(BigDecimal.class), eq("ROUTE-1")))
                .thenReturn(new BigDecimal("50.00"));
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        OrderEntity delivered = configuredDeliveredOrder("ORDER-1", "20.00");
        OrderEntity sellerFault = configuredDeliveredOrder("ORDER-2", "30.00");
        sellerFault.setStatus("CANCELLED");
        sellerFault.setFulfilmentStatus("SELLER_FAULT_CANCELLED_AFTER_PICKUP");

        BigDecimal payout = service.accrueRoutePayoutAtCompletion(
                List.of(delivered, sellerFault), "AGENT-1", "ROUTE-1", LocalDateTime.now());

        assertEquals(new BigDecimal("50.00"), payout);
        verify(jdbc).update(contains("INSERT INTO DELIVERY_PAYOUT_LEDGER"), any(Object[].class));
        verify(jdbc, never()).update(contains("INSERT INTO SELLER_DELIVERY_CHARGE_LEDGER"), any(Object[].class));
    }

    @Test
    void sellerFaultCreatesOnlyTheSellerRiderPayoutLiability() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        com.kuraliupdates.bazaar.entity.SellerEntity seller =
                com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-1").build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").seller(seller)
                .riderPayoutAmountSnapshot(new BigDecimal("40.00"))
                .sellerDeliveryChargeSnapshot(new BigDecimal("70.00")).build();

        service.accrueSellerRiderPayoutLiabilityAfterSellerFault(order, List.of(order), LocalDateTime.now());

        verify(jdbc).update(contains("'RIDER_PAYOUT_ONLY'"), any(Object[].class));
        verify(jdbc, never()).update(contains("'DELIVERY_CHARGE'"), any(Object[].class));
    }

    @Test
    void legacyCombinedPayoutIsAllocatedToTheSellerAtFaultByChargeShare() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        DeliveryChargeAccountingService service = new DeliveryChargeAccountingService(jdbc);
        com.kuraliupdates.bazaar.entity.SellerEntity firstSeller =
                com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-A").build();
        com.kuraliupdates.bazaar.entity.SellerEntity secondSeller =
                com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-B").build();
        OrderEntity first = OrderEntity.builder().orderId("ORDER-A").seller(firstSeller)
                .sellerDeliveryChargeSnapshot(new BigDecimal("60.00"))
                .riderPayoutSnapshot(new BigDecimal("80.00")).build();
        OrderEntity failed = OrderEntity.builder().orderId("ORDER-B").seller(secondSeller)
                .sellerDeliveryChargeSnapshot(new BigDecimal("40.00"))
                .riderPayoutSnapshot(BigDecimal.ZERO)
                .riderPayoutAmountSnapshot(BigDecimal.ZERO).build();

        service.accrueSellerRiderPayoutLiabilityAfterSellerFault(
                failed, List.of(first, failed), LocalDateTime.now());

        org.mockito.ArgumentCaptor<Object[]> values = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("'RIDER_PAYOUT_ONLY'"), values.capture());
        assertEquals(new BigDecimal("32.00"), values.getValue()[3]);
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
