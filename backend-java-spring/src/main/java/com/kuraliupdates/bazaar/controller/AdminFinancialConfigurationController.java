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
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configured delivery commission rate", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminDeliveryCommissionResult.class)))
    public Map<String,Object> configureDeliveryCommission(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Delivery commission rate with audit reason and evidence reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminDeliveryCommissionUpdate.class))) @RequestBody Map<String,Object> request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.configureDeliveryCommission(request, actor);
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
