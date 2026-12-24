package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.AdminOrderReadService;
import com.kuraliupdates.bazaar.service.AdminOrderSupportService;
import com.kuraliupdates.bazaar.service.AdminOrderFulfillmentService;
import com.kuraliupdates.bazaar.service.AdminOrderItemService;
import com.kuraliupdates.bazaar.service.AdminOrderRefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final AdminOrderReadService adminOrderReadService;
    private final AdminOrderSupportService adminOrderSupportService;
    private final AdminOrderFulfillmentService adminOrderFulfillmentService;
    private final AdminOrderItemService adminOrderItemService;
    private final AdminOrderRefundService adminOrderRefundService;

    private UserEntity requireRootAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Object principal = auth == null ? null : auth.getPrincipal();
        UserEntity actor = principal instanceof UserEntity u ? u : null;
        if (actor == null || !Integer.valueOf(1).equals(actor.getIsAdmin())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Root administrator access is required.");
        }
        return actor;
    }

    @GetMapping
    public List<OrderResponse> list(@RequestParam(required = false) String search,
                                   @RequestParam(required = false) String status) {
        requireRootAdmin();
        return adminOrderReadService.list(search, status);
    }

    @PatchMapping("/{orderId}")
    public OrderResponse updateDetails(@PathVariable String orderId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Editable buyer contact and delivery address fields", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderDetailsUpdate.class))) @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderSupportService.updateDetails(orderId, body, actor);
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(@PathVariable String orderId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Optional administrator cancellation reason", required = false, content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderCancellation.class))) @RequestBody(required = false) Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderFulfillmentService.cancel(orderId, body, actor);
    }

    @PutMapping("/{orderId}/items")
    public OrderResponse updateItems(@PathVariable String orderId, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Whole-number quantity update for every existing order item", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderItemsUpdate.class))) @RequestBody Map<String, Object> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderItemService.updateItems(orderId, body, actor);
    }

    @GetMapping("/{orderId}/history")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderHistoryRow.class))))
    public List<Map<String,Object>> history(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.history(orderId);
    }

    @GetMapping("/{orderId}/notes")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderNoteRow.class))))
    public List<Map<String,Object>> notes(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.notes(orderId);
    }

    @PostMapping("/{orderId}/notes")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created internal support note", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderInternalNoteResult.class)))
    public Map<String,Object> addNote(@PathVariable String orderId,@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Internal support note, 1–2,000 characters", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderInternalNote.class))) @RequestBody Map<String,String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderSupportService.addInternalNote(orderId, body, actor);
    }

    @GetMapping("/{orderId}/refunds")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Source-derived success response", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderRefundRow.class))))
    public List<Map<String,Object>> refunds(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.refunds(orderId);
    }

    @PostMapping("/{orderId}/refunds")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created administrator refund request", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderRefundResult.class)))
    public Map<String, Object> requestRefund(@PathVariable String orderId,
                                             @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Refund amount, product commission basis and reason", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderRefundRequest.class))) @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderRefundService.requestRefund(orderId, body, actor);
    }

    @PostMapping("/{orderId}/refunds/{refundId}/processed")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Processed administrator refund and provider reference", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AdminOrderRefundResult.class)))
    public Map<String, Object> markRefundProcessed(@PathVariable String orderId,
                                                    @PathVariable String refundId,
                                                    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Payment-provider transaction reference confirming refund processing", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AdminOrderRefundProcessed.class))) @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderRefundService.markRefundProcessed(orderId, refundId, body, actor);
    }


}