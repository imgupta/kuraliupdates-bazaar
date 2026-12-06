package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class DeliveryEconomicsCalculatorTest {
    @Test
    void leavesCommissionAndPayoutUnconfiguredWhenNoRateExists() {
        var snapshot = DeliveryEconomicsCalculator.snapshot(new BigDecimal("35.00"), null);

        assertEquals("UNCONFIGURED", snapshot.status());
        assertEquals(new BigDecimal("35.00"), snapshot.sellerCharge());
        assertNull(snapshot.kuCommission());
        assertNull(snapshot.riderPayout());
    }

    @Test
    void calculatesCommissionAndStrictlyPositiveRiderShareWithPaiseRounding() {
        var snapshot = DeliveryEconomicsCalculator.snapshot(
                new BigDecimal("35.00"), new BigDecimal("12.5000"));

        assertEquals("CONFIGURED", snapshot.status());
        assertEquals(new BigDecimal("4.38"), snapshot.kuCommission());
        assertEquals(new BigDecimal("30.62"), snapshot.riderPayout());
        assertTrue(snapshot.riderPayout().signum() > 0);
    }

    @Test
    void explicitZeroCommissionIsDifferentFromAnUnconfiguredRate() {
        var snapshot = DeliveryEconomicsCalculator.snapshot(
                new BigDecimal("35.00"), BigDecimal.ZERO);

        assertEquals("CONFIGURED", snapshot.status());
        assertEquals(new BigDecimal("0.00"), snapshot.kuCommission());
        assertEquals(new BigDecimal("35.00"), snapshot.riderPayout());
    }

    @Test
    void rejectsACommissionRateThatWouldEliminateRiderPayout() {
        assertThrows(IllegalArgumentException.class, () ->
                DeliveryEconomicsCalculator.snapshot(new BigDecimal("35.00"), new BigDecimal("100.0000")));
    }

    @Test
    void zeroAllocatedSellerLineDoesNotInventACommissionOrPayout() {
        var snapshot = DeliveryEconomicsCalculator.snapshot(BigDecimal.ZERO, null);

        assertEquals("NOT_APPLICABLE", snapshot.status());
        assertEquals(new BigDecimal("0.00"), snapshot.sellerCharge());
        assertEquals(new BigDecimal("0.00"), snapshot.kuCommission());
        assertEquals(new BigDecimal("0.00"), snapshot.riderPayout());
    }
}
