package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import java.time.Instant;
import java.time.LocalDate;

/** Admin-visible status read model; sensitive tax identity fields are intentionally omitted. */
public record FinancialConfigurationStatusResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "configuration id in the financial configuration status response response") String configurationId,
        @io.swagger.v3.oas.annotations.media.Schema(description = "configuration type in the financial configuration status response response") String configurationType,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Current status in the financial configuration status response response") FinancialContract.RuleApprovalStatus status,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Whether the setting is enabled in the financial configuration status response response") boolean enabled,
        @io.swagger.v3.oas.annotations.media.Schema(description = "created by in the financial configuration status response response") String createdBy,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Creation timestamp in the financial configuration status response response") Instant createdAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "change reason in the financial configuration status response response") String changeReason,
        @io.swagger.v3.oas.annotations.media.Schema(description = "evidence reference in the financial configuration status response response") String evidenceReference,
        @io.swagger.v3.oas.annotations.media.Schema(description = "approved by in the financial configuration status response response") String approvedBy,
        @io.swagger.v3.oas.annotations.media.Schema(description = "approved at in the financial configuration status response response") Instant approvedAt,
        @io.swagger.v3.oas.annotations.media.Schema(description = "effective from in the financial configuration status response response") LocalDate effectiveFrom,
        @io.swagger.v3.oas.annotations.media.Schema(description = "effective to in the financial configuration status response response") LocalDate effectiveTo
) { }
