package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Draft-only request; enabled, approved and actor fields are server-controlled. */
public record TaxRuleDraftRequest(
        @NotBlank @Size(max = 40) String taxCategoryCode,
        @NotNull FinancialContract.ChargeCode chargeCode,
        @NotNull FinancialContract.TaxSupplyType supplyType,
        @NotNull FinancialContract.TaxApplicability taxApplicability,
        @DecimalMin("0.0000") @DecimalMax("100.0000") @Digits(integer = 3, fraction = 4) BigDecimal taxRate,
        @NotNull FinancialContract.PriceMode priceMode,
        @NotNull FinancialContract.JurisdictionMode jurisdictionMode,
        @Valid FinancialContract.TaxComponentSplit taxComponentSplit,
        @Size(max = 40) String classificationCode,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotBlank @Size(max = 500) String changeReason,
        @NotBlank @Size(max = 500) String evidenceReference
) { }
