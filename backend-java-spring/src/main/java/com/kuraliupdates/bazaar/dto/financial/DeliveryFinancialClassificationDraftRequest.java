package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Financial supplier classification only; operational delivery pricing is not duplicated. */
public record DeliveryFinancialClassificationDraftRequest(
        @NotNull FinancialContract.SupplierModel supplierModel,
        @NotNull FinancialContract.Collector collector,
        @NotNull FinancialContract.Beneficiary beneficiary,
        @NotNull FinancialContract.RevenueRecognition revenueRecognition,
        @NotNull FinancialContract.PriceMode deliveryPriceMode,
        @Size(max = 100) String supplierReference,
        @Size(max = 40) String serviceTaxCategoryCode,
        @Size(max = 20) String serviceClassificationCode,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotNull @Size(max = 500) String changeReason,
        @NotNull @Size(max = 500) String evidenceReference
) { }
