package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.SellerCommercialReadService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceDirectoryService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceReadService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceReviewService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceInventoryService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceIngestionService;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerSubscriptionBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBusinessController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final SellerSubscriptionBillingService subscriptionBilling;
    private final SellerCommercialReadService commercialReadService;
    private final SellerPurchaseInvoiceDirectoryService purchaseInvoiceDirectoryService;
    private final SellerPurchaseInvoiceReadService purchaseInvoiceReadService;
    private final SellerPurchaseInvoiceReviewService purchaseInvoiceReviewService;
    private final SellerPurchaseInvoiceInventoryService purchaseInvoiceInventoryService;
    private final SellerPurchaseInvoiceIngestionService purchaseInvoiceIngestionService;

    @PostMapping(value = "/sellers/me/purchase-invoices", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Seller purchase invoice uploaded", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceDetail.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid file or request", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller session or shop approval required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice state or duplicate upload conflicts", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "File scanning service unavailable", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public ResponseEntity<Map<String, Object>> uploadInvoice(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam("file") MultipartFile file) throws IOException {
        SellerEntity seller = currentSeller(authorization);
        Map<String, Object> response = purchaseInvoiceIngestionService.upload(seller,
                file.getOriginalFilename(), file.getContentType(), file.getSize(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/sellers/me/purchase-invoices")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller purchase invoice operation completed", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceDirectoryRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller session or shop approval required", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public List<Map<String, Object>> listInvoices(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceDirectoryService.listNeedsReview(seller.getSellerId());
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/retry-ocr")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller purchase invoice operation completed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceOcrResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller session or shop approval required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice state or duplicate upload conflicts", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> retryInvoiceOcr(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceIngestionService.retryOcr(invoiceId, seller.getSellerId());
    }

    @GetMapping("/sellers/me/purchase-invoices/{invoiceId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller purchase invoice operation completed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceDetail.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller session or shop approval required", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public Map<String,Object> getInvoice(@RequestHeader(value="Authorization", required=false) String authorization,@PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        return purchaseInvoiceReadService.invoice(invoiceId, seller.getSellerId());
    }


    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Manual purchase invoice item added", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceItemMutationResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Requested order, invoice, or item not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid invoice item or review input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice or item state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> addManualItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @PathVariable String invoiceId, @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = ManualItem.class))) @RequestBody ManualItem request) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.addManualItem(invoiceId, seller.getSellerId(),
                request == null ? null : request.name(), request == null ? null : request.quantity(),
                request == null ? null : request.unit(), request == null ? null : request.purchaseCost());
    }

    @PutMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Purchase invoice item reviewed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceItemMutationResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Requested order, invoice, or item not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid invoice item or review input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice or item state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> reviewItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @PathVariable String invoiceId, @PathVariable String itemId,
                                          @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = ReviewItem.class))) @RequestBody ReviewItem request) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.reviewItem(invoiceId, seller.getSellerId(), itemId,
                request == null ? null : request.quantity(), request == null ? null : request.mrp(),
                request == null ? null : request.sellerPrice());
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Purchase invoice item skipped", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceItemMutationResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Requested order, invoice, or item not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> skipItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                        @PathVariable String invoiceId, @PathVariable String itemId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.skipItem(invoiceId, seller.getSellerId(), itemId);
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Purchase invoice posted to inventory", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceReviewResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Requested order, invoice, or item not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid invoice item or review input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice or item state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> postToInventory(@RequestHeader(value = "Authorization", required = false) String authorization,
                                               @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceInventoryService.postToInventory(authorization, seller, invoiceId);
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/complete-review")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Purchase invoice review completed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPurchaseInvoiceReviewResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Requested order, invoice, or item not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid invoice item or review input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Invoice or item state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    })
    public Map<String, Object> completeReview(@RequestHeader(value = "Authorization", required = false) String authorization,
                                              @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.completeReview(invoiceId, seller.getSellerId());
    }

    @GetMapping("/sellers/me/commercial-terms")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Current seller commercial terms", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCommercialTermsView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active session or resource ownership not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public Map<String, Object> commercialTerms(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return commercialReadService.commercialTerms(seller.getSellerId());
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller commercial records", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerSubscriptionInvoiceRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active seller session required", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @GetMapping("/sellers/me/subscription-invoices")
    public List<Map<String,Object>> subscriptionInvoices(
            @RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return subscriptionBilling.invoices(seller.getSellerId());
    }

    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller commercial records", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerCommissionLedgerRow.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Active seller session required", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @GetMapping("/sellers/me/commission-ledger")
    public List<Map<String, Object>> commissionLedger(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return commercialReadService.commissionLedger(seller.getSellerId());
    }

    private SellerEntity currentSeller(String authorization) {
        String token=authorization!=null && authorization.startsWith("Bearer ")?authorization.substring(7).trim():null;
        UserEntity user=authService.requireUser(token);
        if(!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) throw new ApiException(HttpStatus.FORBIDDEN,"An active seller session is required");
        return sellers.findByUserId(user.getUserId()).orElseThrow(()->new ApiException(HttpStatus.FORBIDDEN,"Seller profile required"));
    }
    public record ReviewItem(BigDecimal quantity,BigDecimal mrp,BigDecimal sellerPrice) {}
    public record ManualItem(String name,BigDecimal quantity,String unit,BigDecimal purchaseCost) {}
}
