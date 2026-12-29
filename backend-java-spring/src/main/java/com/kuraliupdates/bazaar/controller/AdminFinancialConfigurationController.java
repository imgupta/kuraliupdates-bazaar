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
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Read-only financial configuration directory; approval does not activate rules", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialConfigurationDirectory.class)))
    public Map<String,Object> list(Authentication actor) {
        requireAdmin(actor);
        return configuration.list();
    }

    @PostMapping("/delivery-commission")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configured delivery commission rate", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminDeliveryCommissionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configured delivery commission rate for future order snapshots", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminDeliveryCommissionResult.class)))
    public Map<String,Object> configureDeliveryCommission(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Delivery commission rate with audit reason and evidence reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminDeliveryCommissionUpdate.class))) @RequestBody Map<String,Object> request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.configureDeliveryCommission(request, actor);
    }

    @PostMapping("/seller-tax-profiles")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inactive seller tax profile draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerTaxProfileDraftResult.class)))
    public Map<String,Object> createSellerTaxProfile(@Valid @RequestBody AdminSellerTaxProfileDraftRequest request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.createSellerTaxProfileDraft(request, actor);
    }

    @PostMapping("/tax-rules")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inactive tax rule draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialDraftResult.class)))
    public Map<String,Object> createTaxRule(@Valid @RequestBody TaxRuleDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createTaxRule(request, actor);
    }

    @PostMapping("/buyer-platform-fee-rules")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inactive buyer platform fee rule draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialDraftResult.class)))
    public Map<String,Object> createBuyerFeeRule(@Valid @RequestBody BuyerPlatformFeeRuleDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createBuyerFeeRule(request, actor);
    }

    @PostMapping("/ku-tax-profiles")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inactive KU tax profile draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialDraftResult.class)))
    public Map<String,Object> createKuTaxProfile(@Valid @RequestBody KuLegalTaxProfileDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createKuTaxProfile(request, actor);
    }

    @PostMapping("/delivery-classifications")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inactive delivery financial classification draft", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialDraftResult.class)))
    public Map<String,Object> createDeliveryClassification(@Valid @RequestBody DeliveryFinancialClassificationDraftRequest request, Authentication actor) {
        requireAdmin(actor);
        return configuration.createDeliveryClassification(request, actor);
    }

    @PostMapping("/{configurationType}/{configurationId}/decision")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Financial configuration review decision; approval does not activate the rule", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminFinancialDecisionResult.class)))
    public Map<String,Object> decide(@PathVariable String configurationType,
            @PathVariable String configurationId, @Valid @RequestBody FinancialRuleApprovalRequest request,
            Authentication actor) {
        requireAdmin(actor);
        return configuration.decide(configurationType, configurationId, request, actor);
    }

    @PutMapping("/buyer-platform-fee-rules/{id}/activation")
    public Map<String,Object> activateBuyerFee(@PathVariable String id, @RequestBody Map<String,Object> request, Authentication actor) {
        requireAdmin(actor);
        if (!(request.get("active") instanceof Boolean active) || !(request.get("reason") instanceof String reason) || !(request.get("evidenceReference") instanceof String evidence))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Boolean active, reason and evidence reference are required");
        return configuration.setBuyerFeeActive(id,active,reason,evidence,actor);
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
    }
}
