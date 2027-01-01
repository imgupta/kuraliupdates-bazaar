package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerBillingInvoiceService;
import com.kuraliupdates.bazaar.service.SellerFinancialReconciliationReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

/** Admin-only read and invoice actions for seller financial reconciliation. */
@RestController
@RequiredArgsConstructor
public class AdminSellerFinancialReconciliationController {
    private final SellerBillingInvoiceService invoices;
    private final SellerFinancialReconciliationReadService reconciliationReads;

    @GetMapping("/admin/seller-financial-reconciliation/sellers")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminReconciliationSellerRow.class))))
    public List<Map<String,Object>> sellers(@RequestParam(required=false) String q, Authentication actor) {
        requireAdmin(actor);
        String term = q == null ? "" : q.trim().toUpperCase(Locale.ROOT);
        if (term.length() > 100) throw bad("Search text is too long");
        return reconciliationReads.sellers(term);
    }

    @GetMapping("/admin/seller-financial-reconciliation/sellers/{sellerId}/orders")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminReconciliationOrderPage.class)))
    public Map<String,Object> orders(@PathVariable String sellerId,
            @RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required=false) String orderStatus,
            @RequestParam(required=false) String paymentStatus,
            @RequestParam(required=false) String invoiceStatus,
            @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="50") int size, Authentication actor) {
        requireAdmin(actor);
        validateRange(from, to);
        if (page < 0 || page > 10000 || size < 1 || size > 100)
            throw bad("Page must be 0–10000 and page size 1–100");
        return reconciliationReads.orders(sellerId, from, to, orderStatus, paymentStatus, invoiceStatus, page, size);
    }

    @GetMapping("/admin/seller-financial-reconciliation/sellers/{sellerId}/summary")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminReconciliationSummary.class)))
    public Map<String,Object> summary(@PathVariable String sellerId,
            @RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required=false) String orderStatus,
            @RequestParam(required=false) String paymentStatus,
            @RequestParam(required=false) String invoiceStatus, Authentication actor) {
        requireAdmin(actor);
        validateRange(from, to);
        return reconciliationReads.summary(sellerId, from, to, orderStatus, paymentStatus, invoiceStatus);
    }

    @GetMapping("/admin/seller-financial-reconciliation/sellers/{sellerId}/issues")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminReconciliationIssueRow.class))))
    public List<Map<String,Object>> issues(@PathVariable String sellerId,
            @RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required=false) String orderStatus,
            @RequestParam(required=false) String paymentStatus,
            @RequestParam(required=false) String invoiceStatus, Authentication actor) {
        requireAdmin(actor);
        validateRange(from, to);
        return reconciliationReads.issues(sellerId, from, to, orderStatus, paymentStatus, invoiceStatus);
    }

    @GetMapping("/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Immutable order financial snapshot, components and seller ledgers", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminReconciliationOrderDetail.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller-scoped order financial snapshot not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String,Object> orderDetail(@PathVariable String sellerId, @PathVariable String orderId,
            Authentication actor) {
        requireAdmin(actor);
        return reconciliationReads.orderDetail(sellerId, orderId);
    }

    @GetMapping("/admin/seller-billing/sellers/{sellerId}/invoices/preview")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller monthly invoice preview", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerInvoicePreview.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid or open billing period", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String,Object> preview(@PathVariable String sellerId,
            @RequestParam LocalDate periodStart, Authentication actor) {
        requireAdmin(actor);
        return invoices.previewSellerMonthly(sellerId, periodStart);
    }

    @PostMapping("/admin/seller-billing/sellers/{sellerId}/invoices")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Issued or idempotently replayed seller monthly invoice", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminSellerInvoiceIssueResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid or open billing period", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Statement changed since preview")
    public Map<String,Object> generate(@PathVariable String sellerId, @io.swagger.v3.oas.annotations.Parameter(required = true) @RequestParam(name = "previewRevision", defaultValue = "") String previewRevision,
            @RequestParam LocalDate periodStart, Authentication actor) {
        requireAdmin(actor);
        return invoices.issueReviewed(sellerId, periodStart, previewRevision);
    }

    @GetMapping("/admin/seller-billing/invoices/{invoiceId}/pdf")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Invoice PDF bytes", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = byte[].class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator access required", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Invoice not found", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<byte[]> invoicePdf(@PathVariable String invoiceId, Authentication actor) {
        requireAdmin(actor);
        String sellerId = reconciliationReads.invoiceSellerId(invoiceId);
        byte[] pdf = invoices.renderInvoicePdf(invoiceId, sellerId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + invoiceId + ".pdf\"")
            .header(HttpHeaders.CACHE_CONTROL, "no-store").body(pdf);
    }

    @GetMapping("/admin/seller-billing/invoices/{invoiceId}/email-status")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminInvoiceEmailStatus.class)))
    public Map<String,Object> emailStatus(@PathVariable String invoiceId, Authentication actor) {
        requireAdmin(actor);
        return reconciliationReads.emailStatus(invoiceId);
    }

    private void requireAdmin(Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
    }
    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || to.isAfter(from.plusMonths(6)))
            throw bad("Select a valid date range of up to six months");
    }
    private ApiException bad(String message) { return new ApiException(HttpStatus.BAD_REQUEST, message); }
}
