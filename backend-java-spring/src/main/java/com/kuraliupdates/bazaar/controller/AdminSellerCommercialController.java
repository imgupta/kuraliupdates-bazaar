package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerSubscriptionBillingService;
import com.kuraliupdates.bazaar.service.SellerCommercialTermsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/sellers")
public class AdminSellerCommercialController {
    private final SellerCommercialTermsService commercialTerms;
    private final SellerSubscriptionBillingService subscriptionBilling;

    @PutMapping("/{sellerId}/commercial-terms")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Saved seller commercial terms", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerCommercialTermsResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid or missing commercial terms", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String,Object> updateTerms(@PathVariable String sellerId,
            @RequestBody CommercialTermsRequest request, Authentication authentication) {
        requireAdmin(authentication);
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Commercial terms are required");
        }
        return commercialTerms.updateTerms(
                sellerId,
                request.pricingModel(),
                request.commissionRate(),
                request.monthlyFee(),
                request.effectiveFrom(),
                authentication == null ? "unknown" : authentication.getName());
    }


    @PostMapping("/subscription-invoices/generate")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSubscriptionGenerationResult.class)))
    public Map<String,Object> generateSubscriptionInvoices(
            @RequestParam(required=false) LocalDate periodStart, Authentication authentication) {
        requireAdmin(authentication);
        LocalDate period=periodStart==null?LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")):periodStart;
        // Invoice generation receives the selected date; only the response labels its month start.
        int created=subscriptionBilling.generateInvoices(period);
        return Map.of("periodStart",period.withDayOfMonth(1),"invoicesCreated",created,
                "message","Subscription invoices created. Sellers pay separately; no funds were collected.");
    }

    @GetMapping("/subscription-invoices")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerSubscriptionInvoiceRow.class))))
    public List<Map<String,Object>> subscriptionInvoices(
            @RequestParam(required=false) String sellerId, Authentication authentication) {
        requireAdmin(authentication);
        return subscriptionBilling.invoices(sellerId);
    }

    @PostMapping("/{sellerId}/subscription-invoices/{invoiceId}/record-payment")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subscription invoice after recording external payment", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerSubscriptionInvoiceRow.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid payment method, reference or invoice state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Payment reference already recorded", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String,Object> recordSubscriptionPayment(@PathVariable String sellerId,
            @PathVariable String invoiceId, @RequestBody SubscriptionPaymentRequest request,
            Authentication authentication) {
        requireAdmin(authentication);
        if(request==null) throw new ApiException(HttpStatus.BAD_REQUEST,"Payment proof is required");
        try {
            return subscriptionBilling.recordExternalPayment(sellerId,invoiceId,
                    request.method(),request.reference(),authentication.getName());
        } catch(IllegalArgumentException | IllegalStateException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST,ex.getMessage());
        } catch(org.springframework.dao.DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT,"This payment reference has already been recorded");
        }
    }

    public record SubscriptionPaymentRequest(String method,String reference) {}

    private void requireAdmin(Authentication authentication) {
        if(authentication==null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN,"Administrator access is required");
        }
    }
    public record CommercialTermsRequest(String pricingModel, BigDecimal commissionRate,
                                         BigDecimal monthlyFee, LocalDate effectiveFrom) {}
}
