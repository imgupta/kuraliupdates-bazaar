package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.service.SellerCommercialLedgerService;
import com.kuraliupdates.bazaar.service.AdminOrderReadService;
import com.kuraliupdates.bazaar.service.AdminOrderSupportService;
import com.kuraliupdates.bazaar.service.AdminOrderFulfillmentService;
import com.kuraliupdates.bazaar.service.AdminOrderItemService;
import com.kuraliupdates.bazaar.service.AdminOrderRefundService;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final JdbcTemplate jdbc;
    private final SellerCommercialLedgerService sellerCommercialLedgerService;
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
    @Transactional(readOnly = true)
    public List<OrderResponse> list(@RequestParam(required = false) String search,
                                   @RequestParam(required = false) String status) {
        requireRootAdmin();
        return adminOrderReadService.list(search, status);
    }

    @PatchMapping("/{orderId}")
    @Transactional
    public OrderResponse updateDetails(@PathVariable String orderId, @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderSupportService.updateDetails(orderId, body, actor);
    }

    @PostMapping("/{orderId}/cancel")
    @Transactional
    public OrderResponse cancel(@PathVariable String orderId, @RequestBody(required = false) Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderFulfillmentService.cancel(orderId, body, actor);
    }

    @PutMapping("/{orderId}/items")
    @Transactional
    public OrderResponse updateItems(@PathVariable String orderId, @RequestBody Map<String, Object> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderItemService.updateItems(orderId, body, actor);
    }

    @GetMapping("/{orderId}/history")
    @Transactional(readOnly=true)
    public List<Map<String,Object>> history(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.history(orderId);
    }

    @GetMapping("/{orderId}/notes")
    @Transactional(readOnly=true)
    public List<Map<String,Object>> notes(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.notes(orderId);
    }

    @PostMapping("/{orderId}/notes")
    @Transactional
    public Map<String,Object> addNote(@PathVariable String orderId,@RequestBody Map<String,String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderSupportService.addInternalNote(orderId, body, actor);
    }

    @GetMapping("/{orderId}/refunds")
    @Transactional(readOnly=true)
    public List<Map<String,Object>> refunds(@PathVariable String orderId) {
        requireRootAdmin();
        return adminOrderReadService.refunds(orderId);
    }

    @PostMapping("/{orderId}/refunds")
    @Transactional
    public Map<String, Object> requestRefund(@PathVariable String orderId,
                                             @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderRefundService.requestRefund(orderId, body, actor);
    }

    @PostMapping("/{orderId}/refunds/{refundId}/processed")
    @Transactional
    public Map<String, Object> markRefundProcessed(@PathVariable String orderId,
                                                    @PathVariable String refundId,
                                                    @RequestBody Map<String, String> body) {
        UserEntity actor = requireRootAdmin();
        return adminOrderRefundService.markRefundProcessed(orderId, refundId, body, actor);
    }

    private void audit(UserEntity actor, OrderEntity order, String action, String reason) {
        jdbc.update("""
            INSERT INTO ADMIN_ACCOUNT_AUDIT
              (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
               ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                order.getOrderId(), order.getBuyerEmail(), action, order.getStatus(), order.getStatus(),
                reason == null ? action : reason, LocalDateTime.now());
    }
    private static String safe(String s) { return s == null ? "" : s; }
    private static String value(Map<String, String> body, String key, String fallback) {
        return body != null && body.containsKey(key) ? safe(body.get(key)).trim() : safe(fallback).trim();
    }
}