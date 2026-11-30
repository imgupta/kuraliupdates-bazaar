package com.kuraliupdates.bazaar.dto.financial;

import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Separate approval command; approver identity comes from the authenticated principal. */
public record FinancialRuleApprovalRequest(
        @NotNull FinancialContract.ApprovalDecision decision,
        @NotBlank @Size(max = 500) String reason,
        @NotBlank @Size(max = 500) String evidenceReference
) { }
