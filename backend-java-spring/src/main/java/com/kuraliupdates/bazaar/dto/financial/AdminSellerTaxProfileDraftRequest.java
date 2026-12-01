package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Admin-authored seller tax-profile version. It is a draft and never activates tax treatment. */
public record AdminSellerTaxProfileDraftRequest(
        @NotBlank @Size(max = 64) String sellerId,
        @NotNull FinancialContract.SellerTaxRegime taxRegime,
        @Size(max = 15) String gstin,
        @Size(max = 180) String legalName,
        @Size(max = 500) String registeredAddress,
        @Size(max = 2) String stateCode,
        @Size(max = 80) String placeOfSupply,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotBlank @Size(max = 500) String changeReason,
        @NotBlank @Size(max = 500) String evidenceReference
) { }
