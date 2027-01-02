package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.kuraliupdates.bazaar.service.SellerService;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/sellers/me")
@RequiredArgsConstructor
public class SellerPaymentController {
    private final SellerService sellerService;
    private final SellerDirectPaymentService payments;

    @GetMapping("/payment-destination")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Current seller payment destination", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPaymentDestinationView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> destination(@RequestHeader(value="Authorization",required=false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return ResponseEntity.ok(payments.destination(seller.getSellerId()));
    }

    @PutMapping("/payment-destination")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Saved seller payment destination", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerPaymentDestinationView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> saveDestination(@RequestHeader(value="Authorization",required=false) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller UPI destination", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerPaymentDestinationUpdate.class))) @RequestBody Map<String,String> body) {
        SellerEntity seller = currentSeller(authorization);
        return ResponseEntity.ok(payments.saveSellerDestination(seller, body == null ? null : body.get("upiId"),
                body == null ? null : body.get("payeeName"), seller.getEmail()));
    }

    @GetMapping("/complaints")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller-owned complaints", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerComplaintView.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<java.util.List<Map<String,Object>>> complaints(@RequestHeader(value="Authorization",required=false) String authorization) {
        return ResponseEntity.ok(payments.sellerOrderIssues(currentSeller(authorization).getSellerId()));
    }

    @GetMapping("/complaints/summary")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller complaint suspension summary", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerComplaintSummaryView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> complaintSummary(@RequestHeader(value="Authorization",required=false) String authorization) {
        return ResponseEntity.ok(payments.sellerComplaintSummary(currentSeller(authorization).getSellerId()));
    }

    @PostMapping("/complaints/{issueId}/response")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller complaint response recorded", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerComplaintResponseResult.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller-owned payment or complaint not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Current payment or complaint state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> respondToComplaint(@RequestHeader(value="Authorization",required=false) String authorization,
            @PathVariable String issueId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller complaint response", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerComplaintResponse.class))) @RequestBody Map<String,String> body) {
        SellerEntity seller = currentSeller(authorization);
        return ResponseEntity.ok(payments.respondToSellerIssue(seller.getSellerId(), issueId,
                body == null ? null : body.get("response"), seller.getEmail()));
    }

    @GetMapping("/payments")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller-owned direct payments", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDirectPaymentView.class)))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<java.util.List<Map<String,Object>>> payments(@RequestHeader(value="Authorization",required=false) String authorization) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(payments.sellerPayments(currentSeller(authorization).getSellerId()));
    }

    @PostMapping("/payments/{paymentId}/decision")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller payment decision recorded", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDirectPaymentView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller-owned payment or complaint not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Current payment or complaint state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "410", description = "Payment submission expired", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> decide(@RequestHeader(value="Authorization",required=false) String authorization,
            @PathVariable String paymentId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller payment decision", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerPaymentDecision.class))) @RequestBody Map<String,Object> body) {
        SellerEntity seller = currentSeller(authorization);
        if (body == null || !(body.get("confirm") instanceof Boolean confirm) ||
                !(body.get("submissionRevision") instanceof String revision) || !revision.matches("[0-9a-f]{64}"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Explicit confirmation and a valid submission revision are required");
        String reason = body.get("reason") instanceof String text ? text : "";
        return ResponseEntity.ok(payments.sellerDecision(seller.getSellerId(), paymentId, confirm, reason, seller.getEmail(), revision));
    }

    @PostMapping("/payments/{paymentId}/refund")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller refund decision recorded", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerDirectPaymentView.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request or business input", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Seller authentication required", content = @io.swagger.v3.oas.annotations.media.Content),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller-owned payment or complaint not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Current payment or complaint state conflicts with this action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Seller profile or operation not authorized", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<Map<String,Object>> refund(@RequestHeader(value="Authorization",required=false) String authorization,
            @PathVariable String paymentId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller payment refund action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerPaymentRefundAction.class))) @RequestBody Map<String,String> body) {
        SellerEntity seller = currentSeller(authorization);
        return ResponseEntity.ok(payments.sellerRefund(seller.getSellerId(), paymentId,
                body == null ? null : body.get("action"), body == null ? null : body.get("reference"),
                body == null ? null : body.get("reason"), seller.getEmail()));
    }

    private SellerEntity currentSeller(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED);
        return sellerService.getCurrentSeller(authorization.substring(7).trim());
    }
}
