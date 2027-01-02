package com.kuraliupdates.bazaar.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Deterministic INR arithmetic for the seller-funded delivery economics snapshot. */
public final class DeliveryEconomicsCalculator {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private DeliveryEconomicsCalculator() { }

    /** Round each seller share to paise without spending more than the remaining charge. */
    static BigDecimal deliveryShare(BigDecimal charge, BigDecimal remaining, BigDecimal sellerSubtotal,
                                    BigDecimal subtotal, boolean last) {
        if (last) return remaining;
        if (subtotal.signum() <= 0) throw new IllegalArgumentException("Delivery requires a positive subtotal");
        return charge.multiply(sellerSubtotal).divide(subtotal, 2, RoundingMode.HALF_UP).min(remaining);
    }

    public record Snapshot(BigDecimal sellerCharge, BigDecimal commissionRate,
            BigDecimal kuCommission, BigDecimal riderPayout, String status) { }

    public static Snapshot snapshot(BigDecimal sellerCharge, BigDecimal commissionRate) {
        if (sellerCharge == null || sellerCharge.signum() < 0) {
            throw new IllegalArgumentException("Seller delivery charge cannot be negative or null");
        }
        BigDecimal charge = sellerCharge.setScale(2, RoundingMode.HALF_UP);
        if (charge.signum() == 0) {
            return new Snapshot(charge, commissionRate, BigDecimal.ZERO.setScale(2),
                    BigDecimal.ZERO.setScale(2), "NOT_APPLICABLE");
        }
        if (commissionRate == null) {
            return new Snapshot(charge, null, null, null, "UNCONFIGURED");
        }
        if (commissionRate.signum() < 0 || commissionRate.compareTo(ONE_HUNDRED) >= 0
                || commissionRate.stripTrailingZeros().scale() > 4) {
            throw new IllegalArgumentException("KU delivery commission must be at least 0 and below 100 percent");
        }
        BigDecimal commission = charge.multiply(commissionRate)
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal riderPayout = charge.subtract(commission).setScale(2, RoundingMode.HALF_UP);
        if (riderPayout.signum() <= 0) {
            throw new IllegalArgumentException("Rider payout must remain strictly positive");
        }
        return new Snapshot(charge, commissionRate, commission, riderPayout, "CONFIGURED");
    }
}
