package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerDirectPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/buyers/orders")
@RequiredArgsConstructor
public class BuyerPaymentController {
    private final SellerDirectPaymentService payments;

    @GetMapping("/sellers/{sellerId}/payment-options")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Available seller payment methods", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerPaymentOptionsView.class)))
    public ResponseEntity<Map<String,Object>> paymentOptions(@PathVariable String sellerId, Authentication auth) {
        requireBuyer(auth);
        return ResponseEntity.ok(payments.buyerPaymentOptions(sellerId));
    }

    @GetMapping("/checkout-groups/{checkoutGroupId}/payments")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Payment state for each seller order in the checkout group", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerPaymentView.class))))
    public ResponseEntity<java.util.List<Map<String,Object>>> groupPayments(@PathVariable String checkoutGroupId, Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.ok(payments.buyerGroupPayments(checkoutGroupId, buyer.getUserId()));
    }

    @GetMapping("/{orderId}/payment")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Buyer-visible payment state and instructions", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerPaymentView.class)))
    public ResponseEntity<Map<String,Object>> payment(@PathVariable String orderId, Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.ok(payments.buyerPayment(orderId, buyer.getUserId()));
    }

    @PostMapping("/{orderId}/payment/utr")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated payment state after UTR submission", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerPaymentView.class)))
    public ResponseEntity<Map<String,Object>> submitUtr(@PathVariable String orderId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Buyer UPI transfer reference and idempotency key", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.BuyerUtrSubmission.class))) @RequestBody Map<String,String> body, Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.ok(payments.submitUtr(orderId, buyer.getUserId(), buyer.getEmail(),
                body == null ? null : body.get("utrReference"), body == null ? null : body.get("idempotencyKey")));
    }

    @PostMapping("/{orderId}/payment/refund")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated payment state after buyer refund request", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerPaymentView.class)))
    public ResponseEntity<Map<String,Object>> requestRefund(@PathVariable String orderId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Buyer payment refund request reason", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.BuyerPaymentRefundRequest.class))) @RequestBody Map<String,String> body, Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.ok(payments.requestRefund(orderId, buyer.getUserId(), buyer.getEmail(), body == null ? null : body.get("reason")));
    }

    @GetMapping("/issues")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Buyer order issue history", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerOrderIssueView.class))))
    public ResponseEntity<java.util.List<Map<String,Object>>> issues(Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.ok(payments.buyerOrderIssues(buyer.getUserId()));
    }

    @PostMapping("/{orderId}/issues")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created buyer order issue", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerOrderIssueCreated.class)))
    public ResponseEntity<Map<String,Object>> issue(@PathVariable String orderId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Buyer order issue category and description", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.BuyerOrderIssueRequest.class))) @RequestBody Map<String,String> body, Authentication auth) {
        UserEntity buyer = requireBuyer(auth);
        return ResponseEntity.status(HttpStatus.CREATED).body(payments.createIssue(orderId, buyer.getUserId(), buyer.getEmail(),
                body == null ? null : body.get("issueType"), body == null ? null : body.get("description")));
    }

    private UserEntity requireBuyer(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity user))
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer session is required");
        boolean allowed = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(a -> "ROLE_BUYER".equalsIgnoreCase(a));
        if (!allowed) throw new ApiException(HttpStatus.FORBIDDEN, "Active session is not a buyer session");
        return user;
    }
}
