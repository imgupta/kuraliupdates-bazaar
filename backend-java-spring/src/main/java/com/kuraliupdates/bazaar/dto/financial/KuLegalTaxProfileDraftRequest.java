package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Draft-only KU legal/tax profile; legal identity and GSTIN require external verification. */
public record KuLegalTaxProfileDraftRequest(
        @NotBlank @Size(max = 180) String legalEntityName,
        @NotNull FinancialContract.TaxRegistrationStatus registrationStatus,
        @Size(max = 15) String gstin,
        @Size(max = 500) String registeredAddress,
        @Size(max = 2) String stateCode,
    @Size(max = 80) String placeOfSupply,
        @Size(max = 24) String invoiceSeriesPrefix,
        @Size(max = 20) String commissionSacCode,
        @Size(max = 20) String buyerPlatformFeeSacCode,
        @Size(max = 20) String sellerPlatformFeeSacCode,
        @Size(max = 20) String deliverySacCode,
        @NotNull FinancialContract.StatutoryAssessment eInvoiceAssessment,
        @NotNull FinancialContract.StatutoryAssessment eWayBillAssessment,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotBlank @Size(max = 500) String changeReason,
        @NotBlank @Size(max = 500) String evidenceReference
) { }
