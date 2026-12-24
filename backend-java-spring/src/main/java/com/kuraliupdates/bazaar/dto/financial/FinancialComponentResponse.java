package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import java.math.BigDecimal;

/** Draft normalized component read shape; no endpoint is wired in G1. */
public record FinancialComponentResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "component key in the financial component response response") String componentKey,
        @io.swagger.v3.oas.annotations.media.Schema(description = "component type in the financial component response response") FinancialContract.ComponentType componentType,
        @io.swagger.v3.oas.annotations.media.Schema(description = "charge code in the financial component response response") FinancialContract.ChargeCode chargeCode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "owner in the financial component response response") FinancialContract.ComponentOwner owner,
        @io.swagger.v3.oas.annotations.media.Schema(description = "payer in the financial component response response") FinancialContract.Payer payer,
        @io.swagger.v3.oas.annotations.media.Schema(description = "supplier model in the financial component response response") FinancialContract.SupplierModel supplierModel,
        @io.swagger.v3.oas.annotations.media.Schema(description = "collector in the financial component response response") FinancialContract.Collector collector,
        @io.swagger.v3.oas.annotations.media.Schema(description = "beneficiary in the financial component response response") FinancialContract.Beneficiary beneficiary,
        @io.swagger.v3.oas.annotations.media.Schema(description = "source type in the financial component response response") FinancialContract.SourceReferenceType sourceType,
        @io.swagger.v3.oas.annotations.media.Schema(description = "source id in the financial component response response") String sourceId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "tax category code in the financial component response response") String taxCategoryCode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "classification code in the financial component response response") String classificationCode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "tax applicability in the financial component response response") FinancialContract.TaxApplicability taxApplicability,
        @io.swagger.v3.oas.annotations.media.Schema(description = "tax component in the financial component response response") FinancialContract.TaxComponent taxComponent,
        @io.swagger.v3.oas.annotations.media.Schema(description = "basis amount in the financial component response response") BigDecimal basisAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "rate in the financial component response response") BigDecimal rate,
        @io.swagger.v3.oas.annotations.media.Schema(description = "tax amount in the financial component response response") BigDecimal taxAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "signed amount in the financial component response response") BigDecimal signedAmount,
        @io.swagger.v3.oas.annotations.media.Schema(description = "rule id in the financial component response response") String ruleId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "rule status in the financial component response response") FinancialContract.RuleApprovalStatus ruleStatus,
        @io.swagger.v3.oas.annotations.media.Schema(description = "display order in the financial component response response") int displayOrder
) { }
