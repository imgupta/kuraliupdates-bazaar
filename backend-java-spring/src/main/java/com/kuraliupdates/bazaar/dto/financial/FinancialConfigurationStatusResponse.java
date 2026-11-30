package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import java.time.Instant;
import java.time.LocalDate;

/** Admin-visible status read model; sensitive tax identity fields are intentionally omitted. */
public record FinancialConfigurationStatusResponse(
        String configurationId,
        String configurationType,
        FinancialContract.RuleApprovalStatus status,
        boolean enabled,
        String createdBy,
        Instant createdAt,
        String changeReason,
        String evidenceReference,
        String approvedBy,
        Instant approvedAt,
        LocalDate effectiveFrom,
        LocalDate effectiveTo
) { }
