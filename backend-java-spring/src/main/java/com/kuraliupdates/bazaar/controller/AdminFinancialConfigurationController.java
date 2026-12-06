package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.financial.*;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.AdminFinancialConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.math.BigDecimal;

/** Thin admin boundary; financial configuration writes and audit transactions live in the service. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/financial-configuration")
public class AdminFinancialConfigurationController {
    private final AdminFinancialConfigurationService configuration;

    @GetMapping
    public Map<String,Object> list(Authentication actor) {
        requireAdmin(actor);
        return configuration.list();
    }

    @PostMapping("/delivery-commission")
    public Map<String,Object> configureDeliveryCommission(@RequestBody Map<String,Object> request,
            Authentication actor) {
        requireAdmin(actor);
        BigDecimal rate;
        try {
            rate = new BigDecimal(String.valueOf(request.get("rate")));
        } catch (RuntimeException invalid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A numeric delivery commission rate is required");
        }
        return configuration.configureDeliveryCommission(rate,
                request.get("changeReason") == null ? null : String.valueOf(request.get("changeReason")),
                request.get("evidenceReference") == null ? null : String.valueOf(request.get("evidenceReference")),
                actor);
    }

    @PostMapping("/seller-tax-profiles")
    public Map<String,Object> createSellerTaxProfile(@Valid @RequestBody AdminSellerTaxProfileDraftRequest request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.createSellerTaxProfileDraft(request, actor);
    }

    @PostMapping("/tax-rules")
    public Map<String,Object> createTaxRule(@Valid @RequestBody TaxRuleDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createTaxRule(request, actor);
    }

    @PostMapping("/buyer-platform-fee-rules")
    public Map<String,Object> createBuyerFeeRule(@Valid @RequestBody BuyerPlatformFeeRuleDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createBuyerFeeRule(request, actor);
    }

    @PostMapping("/ku-tax-profiles")
    public Map<String,Object> createKuTaxProfile(@Valid @RequestBody KuLegalTaxProfileDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createKuTaxProfile(request, actor);
    }

    @PostMapping("/delivery-classifications")
    public Map<String,Object> createDeliveryClassification(@Valid @RequestBody DeliveryFinancialClassificationDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createDeliveryClassification(request, actor);
    }

    @PostMapping("/{configurationType}/{configurationId}/decision")
    public Map<String,Object> decide(@PathVariable String configurationType,
            @PathVariable String configurationId, @Valid @RequestBody FinancialRuleApprovalRequest request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.decide(configurationType, configurationId, request, actor);
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
    }
}
