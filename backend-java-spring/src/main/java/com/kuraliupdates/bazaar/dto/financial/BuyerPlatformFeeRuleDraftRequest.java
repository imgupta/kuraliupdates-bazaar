package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Draft-only buyer fee contract, distinct from V64 seller platform fees. */
public record BuyerPlatformFeeRuleDraftRequest(
        @NotNull FinancialContract.FeeScope scope,
        @Size(max = 80) String scopeReference,
        @NotNull FinancialContract.FeeModel feeModel,
        @DecimalMin("0.000") @Digits(integer = 9, fraction = 3) BigDecimal feeValue,
        @Valid List<FeeTierDraft> tiers,
        @NotNull FinancialContract.FeeBasis basis,
        @Size(max = 40) String taxCategoryCode,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotBlank @Size(max = 500) String changeReason,
        @NotBlank @Size(max = 500) String evidenceReference
) {
    public record FeeTierDraft(
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal minimumBasis,
            @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal maximumBasis,
            @NotNull FinancialContract.FeeModel feeModel,
            @NotNull @DecimalMin("0.000") @Digits(integer = 9, fraction = 3) BigDecimal feeValue
    ) { }
}
