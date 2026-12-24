package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerReturnService;
import com.kuraliupdates.bazaar.service.SellerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SellerReturnController {
    private final SellerReturnService returns;
    private final SellerService sellers;

    @PostMapping("/buyers/orders/{orderId}/returns")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created buyer return case", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerReturnCaseView.class)))
    public ResponseEntity<Map<String,Object>> request(@PathVariable String orderId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Buyer return request for an order item", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.BuyerReturnRequest.class))) @RequestBody Map<String,Object> body,Authentication auth) {
        UserEntity buyer=requireRole(auth,"ROLE_BUYER");
        String itemId=body==null?null:String.valueOf(body.getOrDefault("itemId",""));
        int quantity;
        try { quantity=Integer.parseInt(String.valueOf(body==null?null:body.get("quantity"))); }
        catch(Exception ex){throw new ApiException(HttpStatus.BAD_REQUEST,"A valid return quantity is required");}
        String reason=body==null?null:String.valueOf(body.getOrDefault("reason",""));
        return ResponseEntity.status(HttpStatus.CREATED).body(returns.request(orderId,itemId,quantity,reason,buyer));
    }

    @GetMapping("/buyers/orders/{orderId}/return-eligibility")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Per-item return eligibility and remaining quantity", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerReturnEligibilityItem.class))))
    public ResponseEntity<List<Map<String,Object>>> returnEligibility(@PathVariable String orderId,Authentication auth) {
        return ResponseEntity.ok(returns.buyerReturnEligibility(orderId,requireRole(auth,"ROLE_BUYER")));
    }

    @GetMapping("/buyers/me/returns")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Buyer return history", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.BuyerReturnHistoryItem.class))))
    public ResponseEntity<List<Map<String,Object>>> buyerReturns(Authentication auth) {
        return ResponseEntity.ok(returns.buyerCases(requireRole(auth,"ROLE_BUYER").getUserId()));
    }

    @GetMapping("/sellers/me/returns")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller return cases", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerReturnCaseView.class))))
    public ResponseEntity<List<Map<String,Object>>> sellerReturns(@RequestHeader(value="Authorization",required=false) String authorization) {
        return ResponseEntity.ok(returns.sellerCases(currentSeller(authorization).getSellerId()));
    }

    @PostMapping("/sellers/me/returns/{returnId}/decision")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller return case after decision", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerReturnCaseView.class)))
    public ResponseEntity<Map<String,Object>> decision(@PathVariable String returnId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller return decision", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerReturnDecision.class))) @RequestBody Map<String,String> body,@RequestHeader(value="Authorization",required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        boolean approve=requiredBoolean(body,"approve");
        return ResponseEntity.ok(returns.sellerDecision(seller.getSellerId(),returnId,approve,body.get("reason"),seller.getUserId()));
    }

    @PostMapping("/sellers/me/returns/{returnId}/receipt")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller return case after receipt inspection", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerReturnCaseView.class)))
    public ResponseEntity<Map<String,Object>> receipt(@PathVariable String returnId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller inspection receipt for returned goods", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerReturnReceipt.class))) @RequestBody Map<String,Object> body,@RequestHeader(value="Authorization",required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        int accepted;
        try { accepted=Integer.parseInt(String.valueOf(body==null?null:body.get("acceptedQuantity"))); }
        catch(Exception ex) { throw new ApiException(HttpStatus.BAD_REQUEST,"A valid accepted quantity is required"); }
        return ResponseEntity.ok(returns.sellerConfirmReceipt(seller.getSellerId(),returnId,accepted,
                body==null?null:String.valueOf(body.get("condition")),body==null?null:String.valueOf(body.get("note")),seller.getUserId()));
    }

    @PostMapping("/sellers/me/returns/{returnId}/refund")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller return case after refund action", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerReturnCaseView.class)))
    public ResponseEntity<Map<String,Object>> refund(@PathVariable String returnId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller refund action and external reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerReturnRefund.class))) @RequestBody Map<String,String> body,@RequestHeader(value="Authorization",required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return ResponseEntity.ok(returns.sellerRefund(seller.getSellerId(),returnId,body==null?null:body.get("action"),
                body==null?null:body.get("method"),body==null?null:body.get("reference"),seller.getUserId()));
    }

    @GetMapping("/delivery/returns/available")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Available return pickup jobs", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.DeliveryReturnJobView.class))))
    public ResponseEntity<List<Map<String,Object>>> available(Authentication auth) {
        return ResponseEntity.ok(returns.availablePickupJobs(requireRole(auth,"ROLE_DELIVERY")));
    }

    @GetMapping("/delivery/returns/mine")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Return pickup jobs assigned to the authenticated delivery partner", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.DeliveryReturnJobView.class))))
    public ResponseEntity<List<Map<String,Object>>> assigned(Authentication auth) {
        return ResponseEntity.ok(returns.assigned(requireRole(auth,"ROLE_DELIVERY")));
    }

    @PostMapping("/delivery/returns/{returnId}/claim")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Claimed return pickup job", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.DeliveryReturnJobView.class)))
    public ResponseEntity<Map<String,Object>> claim(@PathVariable String returnId,Authentication auth) {
        return ResponseEntity.ok(returns.claim(returnId,requireRole(auth,"ROLE_DELIVERY")));
    }

    @PostMapping("/delivery/returns/{returnId}/pickup")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Return pickup confirmation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.DeliveryReturnJobView.class)))
    public ResponseEntity<Map<String,Object>> pickup(@PathVariable String returnId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Delivery return pickup or handover proof reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.DeliveryReturnReference.class))) @RequestBody Map<String,String> body,Authentication auth) {
        return ResponseEntity.ok(returns.pickup(returnId,body==null?null:body.get("reference"),requireRole(auth,"ROLE_DELIVERY")));
    }

    @PostMapping("/delivery/returns/{returnId}/handover")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Return handover confirmation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.DeliveryReturnJobView.class)))
    public ResponseEntity<Map<String,Object>> handover(@PathVariable String returnId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Delivery return handover proof reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.DeliveryReturnReference.class))) @RequestBody Map<String,String> body,Authentication auth) {
        return ResponseEntity.ok(returns.handover(returnId,body==null?null:body.get("reference"),requireRole(auth,"ROLE_DELIVERY")));
    }

    private boolean requiredBoolean(Map<String,String> body,String key) {
        String value=body==null?null:body.get(key);
        if(value==null || !("true".equalsIgnoreCase(value.trim()) || "false".equalsIgnoreCase(value.trim())))
            throw new ApiException(HttpStatus.BAD_REQUEST,"A valid approve decision is required");
        return Boolean.parseBoolean(value.trim());
    }

    private SellerEntity currentSeller(String authorization) {
        if(authorization==null||!authorization.startsWith("Bearer ")) throw new ApiException(HttpStatus.UNAUTHORIZED,"Seller session is required");
        return sellers.getCurrentSeller(authorization.substring(7).trim());
    }

    private UserEntity requireRole(Authentication auth,String role) {
        if(auth==null||!(auth.getPrincipal() instanceof UserEntity user))
            throw new ApiException(HttpStatus.UNAUTHORIZED,"An authenticated session is required");
        boolean allowed=auth.getAuthorities()!=null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(role::equalsIgnoreCase);
        if(!allowed) throw new ApiException(HttpStatus.FORBIDDEN,"Active "+role.substring(5).toLowerCase()+" session is required");
        return user;
    }
}
