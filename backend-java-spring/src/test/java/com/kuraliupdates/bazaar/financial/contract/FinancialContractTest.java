package com.kuraliupdates.bazaar.financial.contract;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FinancialContractTest {
    @Test
    void inrRoundingPolicyIsExplicitAndDeterministic() {
        FinancialContract.RoundingPolicy policy = FinancialContract.RoundingPolicy.inrDefault();
        assertEquals(2, policy.moneyScale());
        assertEquals(FinancialContract.MoneyRoundingMode.HALF_UP, policy.moneyRoundingMode());
        assertEquals(4, policy.rateScale());
        assertEquals(FinancialContract.PaiseAllocationMethod.LARGEST_REMAINDER, policy.allocationMethod());
        assertEquals(FinancialContract.AllocationTieBreak.SOURCE_REFERENCE_ASC, policy.tieBreak());
    }

    @Test
    void allNewFinancialFlagsAreOffByDefault() {
        FinancialContract.FinancialFeatureFlags flags = FinancialContract.FinancialFeatureFlags.disabled();
        assertAll(
                () -> assertFalse(flags.buyerProductGstDisplay()),
                () -> assertFalse(flags.buyerPlatformFee()),
                () -> assertFalse(flags.buyerServiceGst()),
                () -> assertFalse(flags.commissionGst()),
                () -> assertFalse(flags.sellerPlatformFeeGst()),
                () -> assertFalse(flags.statutoryTaxInvoice()),
                () -> assertFalse(flags.invoiceEmailDelivery()),
                () -> assertFalse(flags.financialRuleMutations())
        );
    }

    @Test
    void componentTypesMatchTheV67DatabaseVocabulary() {
        assertEquals(13, FinancialContract.ComponentType.values().length);
        assertEquals(FinancialContract.ComponentType.PRODUCT_GST, FinancialContract.ComponentType.valueOf("PRODUCT_GST"));
        assertEquals(FinancialContract.ComponentType.SELLER_PLATFORM_FEE_GST,
                FinancialContract.ComponentType.valueOf("SELLER_PLATFORM_FEE_GST"));
    }
}
