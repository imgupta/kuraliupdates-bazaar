package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Draft-only seller profile. Seller identity is resolved from authenticated session. */
public record SellerTaxProfileDraftRequest(
        @NotNull FinancialContract.SellerTaxRegime taxRegime,
        @Size(max = 15) String gstin,
        @Size(max = 180) String legalName,
        @Size(max = 500) String registeredAddress,
        @Size(max = 2) String stateCode,
        @Size(max = 80) String placeOfSupply,
        @NotNull FinancialContract.RuleApprovalStatus verificationStatus,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @Size(max = 500) String changeReason,
        @Size(max = 500) String evidenceReference
) { }
