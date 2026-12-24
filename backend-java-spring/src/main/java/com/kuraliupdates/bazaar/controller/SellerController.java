package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.dto.seller.SellerDiscountRequest;
import com.kuraliupdates.bazaar.entity.BillDiscountEntity;
import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerService;
import com.kuraliupdates.bazaar.service.SellerOrderAdjustmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/sellers")
@RequiredArgsConstructor
@Tag(name = "Seller API", description = "Authenticated seller store, inventory, orders and pricing operations")
public class SellerController {
    private final SellerService sellerService;
    private final AuthService authService;
    private final SellerOrderAdjustmentService orderAdjustmentService;

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated seller store")
    public ResponseEntity<SellerEntity> getCurrentSeller(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(sellerService.getCurrentSeller(bearerToken(authorization)));
    }


    public record SellerAddressUpdateRequest(
            @io.swagger.v3.oas.annotations.media.Schema(description = "Shop postal address", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, maxLength = 500) @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String address,
            @io.swagger.v3.oas.annotations.media.Schema(description = "Shop locality", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, maxLength = 150) @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 150) String locality,
            @io.swagger.v3.oas.annotations.media.Schema(description = "Latitude in decimal degrees", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, minimum = "-90", maximum = "90") @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("-90.0") @jakarta.validation.constraints.DecimalMax("90.0") java.math.BigDecimal latitude,
            @io.swagger.v3.oas.annotations.media.Schema(description = "Longitude in decimal degrees", requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, minimum = "-180", maximum = "180") @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("-180.0") @jakarta.validation.constraints.DecimalMax("180.0") java.math.BigDecimal longitude) {}

    @PutMapping("/me/address")
    @Operation(summary = "Update the authenticated seller's shop address and map pin; resets location verification")
    public ResponseEntity<SellerEntity> updateMyAddress(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody SellerAddressUpdateRequest request) {
        return ResponseEntity.ok(sellerService.updateOwnAddress(bearerToken(authorization),
                request.address(), request.locality(), request.latitude(), request.longitude()));
    }

    @PutMapping("/me/availability")
    @Operation(summary = "Open or close the authenticated seller store")
    public ResponseEntity<SellerEntity> updateStoreAvailability(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller store open/closed flag", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerStoreAvailabilityUpdate.class))) @RequestBody java.util.Map<String, Boolean> payload) {
        Boolean open = payload == null ? null : payload.get("open");
        if (open == null) throw new com.kuraliupdates.bazaar.exception.ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "The open flag is required");
        return ResponseEntity.ok(sellerService.updateStoreAvailability(bearerToken(authorization), open));
    }

    @GetMapping("/me/products")
    @Operation(summary = "Get products owned by the authenticated seller")
    public ResponseEntity<List<ProductResponse>> getMyProducts(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(sellerService.getProducts(bearerToken(authorization)));
    }

    @PostMapping("/me/products")
    @Operation(summary = "Add product for the authenticated approved seller")
    public ResponseEntity<ProductResponse> addMyProduct(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody SellerProductRequest request) {
        return ResponseEntity.ok(sellerService.addProduct(bearerToken(authorization), request));
    }

    @PutMapping("/me/products/{productId}")
    @Operation(summary = "Update product owned by the authenticated seller")
    public ResponseEntity<ProductResponse> updateMyProduct(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String productId,
            @Valid @RequestBody SellerProductRequest request) {
        return ResponseEntity.ok(sellerService.updateProduct(bearerToken(authorization), productId, request));
    }

    @DeleteMapping("/me/products/{productId}")
    @Operation(summary = "Delete product owned by the authenticated seller")
    public ResponseEntity<Void> deleteMyProduct(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String productId) {
        sellerService.deleteProduct(bearerToken(authorization), productId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/orders")
    @Operation(summary = "Get orders for the authenticated seller")
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(sellerService.getOrders(bearerToken(authorization)));
    }

    @GetMapping("/me/order-adjustments")
    @Operation(summary = "List this seller's unavailable-item adjustments and seller-executed refunds")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller unavailable-item adjustment and refund history; destination details remain masked", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerOrderAdjustmentBatchView.class))))
    public ResponseEntity<List<java.util.Map<String,Object>>> getMyOrderAdjustments(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(orderAdjustmentService.sellerCases(bearerToken(authorization)));
    }

    @PostMapping("/me/orders/{orderId}/unavailable-items")
    @Operation(summary = "Mark one or more order item quantities unavailable after seller acceptance")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created unavailable-item adjustment batch", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerOrderAdjustmentBatchView.class)))
    public ResponseEntity<java.util.Map<String,Object>> markOrderItemsUnavailable(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String orderId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Unavailable order item selections and reason; use a unique Idempotency-Key header", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerUnavailableItemsRequest.class))) @RequestBody java.util.Map<String,Object> payload) {
        Object rawItems = payload == null ? null : payload.get("items");
        if (!(rawItems instanceof List<?> items))
            return ResponseEntity.<java.util.Map<String,Object>>badRequest().build();
        for (Object item : items) {
            if (!(item instanceof java.util.Map<?,?>))
                return ResponseEntity.<java.util.Map<String,Object>>badRequest().build();
        }
        Object rawReason = payload == null ? null : payload.get("reason");
        String reason = rawReason instanceof String value ? value : null;
        return ResponseEntity.ok(orderAdjustmentService.create(bearerToken(authorization), orderId, items, reason, idempotencyKey));
    }

    @PostMapping("/me/order-adjustments/{batchId}/refund/destination")
    @Operation(summary = "Reveal buyer refund destination after an explicit seller action; access is audited")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Audited buyer refund destination reveal; includes the submitted destination details", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerRefundDestinationRevealView.class)))
    public ResponseEntity<java.util.Map<String,Object>> revealOrderRefundDestination(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String batchId) {
        return ResponseEntity.ok(orderAdjustmentService.revealRefundDestination(bearerToken(authorization), batchId));
    }

    @PostMapping("/me/order-adjustments/{batchId}/refund/start")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller refund moved to transfer-pending state", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerOrderAdjustmentBatchView.class)))
    public ResponseEntity<java.util.Map<String,Object>> startExternalOrderRefund(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String batchId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Buyer refund destination version returned by reveal", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerRefundStartRequest.class))) @RequestBody java.util.Map<String,String> payload) {
        return ResponseEntity.ok(orderAdjustmentService.startRefund(bearerToken(authorization), batchId,
                payload == null ? null : payload.get("destinationVersion")));
    }

    @PostMapping("/me/order-adjustments/{batchId}/refund/complete")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller refund completion recorded with external reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerOrderAdjustmentBatchView.class)))
    public ResponseEntity<java.util.Map<String,Object>> completeExternalOrderRefund(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String batchId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "External bank/UPI refund reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerRefundCompletionRequest.class))) @RequestBody java.util.Map<String,String> payload) {
        return ResponseEntity.ok(orderAdjustmentService.completeRefund(bearerToken(authorization), batchId,
                payload == null ? null : payload.get("reference")));
    }

    @PostMapping("/me/order-adjustments/{batchId}/refund/failed")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller refund failure recorded after confirmation that no transfer occurred", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerOrderAdjustmentBatchView.class)))
    public ResponseEntity<java.util.Map<String,Object>> failExternalOrderRefund(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String batchId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller confirmation that no external refund transfer occurred", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerRefundFailureRequest.class))) @RequestBody java.util.Map<String,Object> payload) {
        return ResponseEntity.ok(orderAdjustmentService.refundFailed(bearerToken(authorization), batchId,
                payload != null && Boolean.TRUE.equals(payload.get("confirmsNoTransfer")),
                payload == null ? null : String.valueOf(payload.getOrDefault("reason", ""))));
    }

    @PostMapping("/me/orders/{orderId}/status")
    @Operation(summary = "Advance a seller order through its allowed lifecycle")
    public ResponseEntity<OrderResponse> updateMyOrderStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String orderId,
            @RequestParam String status) {
        return ResponseEntity.ok(sellerService.updateOrderStatus(bearerToken(authorization), orderId, status));
    }

    @GetMapping("/me/discounts")
    public ResponseEntity<List<BillDiscountEntity>> getMyDiscounts(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(sellerService.getDiscounts(bearerToken(authorization)));
    }

    @PostMapping("/me/discounts")
    public ResponseEntity<BillDiscountEntity> addMyDiscount(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody SellerDiscountRequest request) {
        return ResponseEntity.ok(sellerService.addDiscount(bearerToken(authorization), request));
    }

    @DeleteMapping("/me/discounts/{ruleId}")
    public ResponseEntity<Void> deleteMyDiscount(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String ruleId) {
        sellerService.deleteDiscount(bearerToken(authorization), ruleId);
        return ResponseEntity.noContent().build();
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        return authorization.substring(7).trim();
    }
}