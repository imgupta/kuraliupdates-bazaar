package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import java.math.BigDecimal;

/** Draft normalized component read shape; no endpoint is wired in G1. */
public record FinancialComponentResponse(
        String componentKey,
        FinancialContract.ComponentType componentType,
        FinancialContract.ChargeCode chargeCode,
        FinancialContract.ComponentOwner owner,
        FinancialContract.Payer payer,
        FinancialContract.SupplierModel supplierModel,
        FinancialContract.Collector collector,
        FinancialContract.Beneficiary beneficiary,
        FinancialContract.SourceReferenceType sourceType,
        String sourceId,
        String taxCategoryCode,
        String classificationCode,
        FinancialContract.TaxApplicability taxApplicability,
        FinancialContract.TaxComponent taxComponent,
        BigDecimal basisAmount,
        BigDecimal rate,
        BigDecimal taxAmount,
        BigDecimal signedAmount,
        String ruleId,
        FinancialContract.RuleApprovalStatus ruleStatus,
        int displayOrder
) { }
