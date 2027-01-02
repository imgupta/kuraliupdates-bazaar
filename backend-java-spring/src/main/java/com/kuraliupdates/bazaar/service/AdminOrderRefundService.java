package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.EmptyResultDataAccessException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminOrderRefundService {
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;
    private final SellerCommercialLedgerService sellerCommercialLedgerService;

    @Transactional
    public Map<String, Object> requestRefund(String orderId, Map<String, String> body, UserEntity actor) {
        OrderEntity order = lockOrder(orderId);
        if (!"PAID".equalsIgnoreCase(safe(order.getPaymentStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund requests are only allowed for paid orders.");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(value(body, "amount", "")).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid refund amount.");
        }
        if (amount.signum() <= 0 || amount.compareTo(order.getTotalAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Refund must be greater than zero and no more than the order total.");
        }
        Integer sellerReturns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_RETURN_CASES WHERE ORDER_ID=? AND STATUS NOT IN ('REJECTED','CANCELLED')",
                Integer.class, orderId);
        Integer sellerAdjustments = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=? AND STATUS IN ('REFUND_DETAILS_REQUIRED','REFUND_READY','REFUND_PENDING','REFUND_REPORTED')",
                Integer.class, orderId);
        Integer legacyRefunds = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ORDER_SELLER_PAYMENTS WHERE ORDER_ID=? AND REFUND_STATUS IN ('REQUESTED','INITIATED_BY_SELLER','COMPLETED_BY_SELLER')",
                Integer.class, orderId);
        if ((sellerReturns != null && sellerReturns > 0) || (sellerAdjustments != null && sellerAdjustments > 0)
                || (legacyRefunds != null && legacyRefunds > 0)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A seller return or refund is already open or recorded for this order; reconcile it before requesting an administrator refund.");
        }
        String commissionBasisText = value(body, "commissionRefundBasis", "");
        if (commissionBasisText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Product refund basis is required; enter 0 only for delivery/other-only refunds.");
        }
        BigDecimal commissionRefundBasis;
        try {
            BigDecimal rawBasis = new BigDecimal(commissionBasisText);
            if (rawBasis.signum() < 0) throw new NumberFormatException();
            commissionRefundBasis = rawBasis.setScale(2, RoundingMode.HALF_UP);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter a valid product refund basis excluding GST and delivery.");
        }
        if (commissionRefundBasis.compareTo(amount) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Product commission refund basis cannot exceed the total refund amount.");
        }
        List<Map<String, Object>> snapshot = jdbc.queryForList(
                "SELECT COMMISSION_BASIS_AMOUNT FROM ORDER_FINANCIAL_SNAPSHOTS WHERE ORDER_ID=?", orderId);
        BigDecimal orderCommissionBasis;
        if (!snapshot.isEmpty()) {
            orderCommissionBasis = (BigDecimal) snapshot.get(0).get("COMMISSION_BASIS_AMOUNT");
            if (orderCommissionBasis == null) {
                if (commissionRefundBasis.signum() > 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "This order has no configured commission basis; a product commission refund basis cannot be recorded.");
                }
                orderCommissionBasis = BigDecimal.ZERO;
            }
        } else {
            // Only pre-V67 legacy orders without a financial snapshot use the historical subtotal less discounts fallback.
            orderCommissionBasis = order.getSubtotal() == null ? null : order.getSubtotal();
            if (orderCommissionBasis != null && order.getBillDiscountAmount() != null)
                orderCommissionBasis = orderCommissionBasis.subtract(order.getBillDiscountAmount());
            if (orderCommissionBasis != null && order.getCouponDiscountAmount() != null)
                orderCommissionBasis = orderCommissionBasis.subtract(order.getCouponDiscountAmount());
            if (orderCommissionBasis != null)
                orderCommissionBasis = orderCommissionBasis.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }
        if (orderCommissionBasis == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The order product commission basis is unavailable; request a manual financial review.");
        }
        Integer unknownPriorBasis = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS IN ('REQUESTED','PROCESSED') AND COMMISSION_REFUND_BASIS IS NULL",
                Integer.class, orderId);
        if (unknownPriorBasis != null && unknownPriorBasis > 0 && commissionRefundBasis.signum() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An earlier admin refund has no recorded product commission basis; reconcile that refund before requesting another product refund.");
        }
        BigDecimal alreadyCommissionBasis = jdbc.queryForObject(
                "SELECT NVL(SUM(COMMISSION_REFUND_BASIS),0) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS IN ('REQUESTED','PROCESSED')",
                BigDecimal.class, orderId);
        if (alreadyCommissionBasis.add(commissionRefundBasis).compareTo(orderCommissionBasis) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Product refund basis exceeds the remaining commission-bearing order value.");
        }
        BigDecimal already = jdbc.queryForObject(
                "SELECT NVL(SUM(AMOUNT),0) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS IN ('REQUESTED','PROCESSED')",
                BigDecimal.class, orderId);
        if (already.add(amount).compareTo(order.getTotalAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund would exceed the remaining refundable amount.");
        }
        String id = UUID.randomUUID().toString();
        String reason = value(body, "reason", "Admin refund request").trim();
        if (reason.isBlank()) reason = "Admin refund request";
        if (reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refund reason must be 500 characters or fewer.");
        }
        jdbc.update("INSERT INTO ADMIN_ORDER_REFUNDS (REFUND_ID,ORDER_ID,AMOUNT,COMMISSION_REFUND_BASIS,STATUS,REASON,REQUESTED_BY,REQUESTED_AT) VALUES (?,?,?,?,'REQUESTED',?,?,?)",
                id, orderId, amount, commissionRefundBasis, reason, actor.getEmail(), LocalDateTime.now());
        recordEvent(order, actor, "REFUND_REQUESTED", "Refund request ₹" + amount + ": " + reason);
        queueCustomerNotice(order, "REFUND_REQUESTED",
                "A refund of ₹" + amount + " has been requested for order " + orderId
                        + ". Processing is subject to payment-provider confirmation.");
        return Map.of("refundId", id, "amount", amount,
                "commissionRefundBasis", commissionRefundBasis, "status", "REQUESTED");
    }

    @Transactional
    public Map<String, Object> markRefundProcessed(String orderId, String refundId,
                                                    Map<String, String> body, UserEntity actor) {
        OrderEntity order = lockOrder(orderId);
        String reference = value(body, "transactionReference", "");
        if (reference.isBlank() || reference.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A payment-provider transaction reference is required.");
        }
        Map<String, Object> refund;
        try {
            refund = jdbc.queryForMap(
                    "SELECT AMOUNT,COMMISSION_REFUND_BASIS FROM ADMIN_ORDER_REFUNDS WHERE REFUND_ID=? AND ORDER_ID=? AND STATUS='REQUESTED' FOR UPDATE",
                    refundId, orderId);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund is missing or is not awaiting processing.");
        }
        int changed = jdbc.update(
                "UPDATE ADMIN_ORDER_REFUNDS SET STATUS='PROCESSED',TRANSACTION_REFERENCE=?,PROCESSED_BY=?,PROCESSED_AT=? WHERE REFUND_ID=? AND ORDER_ID=? AND STATUS='REQUESTED'",
                reference, actor.getEmail(), LocalDateTime.now(), refundId, orderId);
        if (changed != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund is missing or is not awaiting processing.");
        }
        BigDecimal commissionBasis = (BigDecimal) refund.get("COMMISSION_REFUND_BASIS");
        BigDecimal processed = jdbc.queryForObject(
                "SELECT SUM(AMOUNT) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS='PROCESSED'",
                BigDecimal.class, orderId);
        if (!(refund.get("AMOUNT") instanceof BigDecimal amount) || amount.signum() <= 0
                || processed == null || processed.compareTo(amount) < 0 || order.getTotalAmount() == null || processed.compareTo(order.getTotalAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund totals require reconciliation.");
        }
        if (processed.compareTo(order.getTotalAmount()) == 0) {
            if (order.getSeller() == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Order seller unavailable for buyer fee reconciliation.");
            // Acquire the seller lock before the commission ledger row, as in adjustment refunds.
            sellerCommercialLedgerService.reverseFullBuyerFee(orderId, order.getSeller().getSellerId());
        }
        if (commissionBasis != null && commissionBasis.signum() > 0) {
            if (order.getSeller() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Order seller is unavailable for commission reconciliation.");
            }
            sellerCommercialLedgerService.reverseCommission(Map.of("ORDER_ID", orderId,
                    "SELLER_ID", order.getSeller().getSellerId(), "RETURN_AMOUNT", commissionBasis), refundId);
        }
        recordEvent(order, actor, "REFUND_PROCESSED", "Refund processed; provider reference " + reference);
        queueCustomerNotice(order, "REFUND_PROCESSED",
                "A refund for order " + orderId + " has been marked processed. Reference: " + reference);
        return Map.of("refundId", refundId, "status", "PROCESSED", "transactionReference", reference,
                "commissionRefundBasis", commissionBasis == null ? "UNKNOWN" : commissionBasis);
    }

    private OrderEntity lockOrder(String id) {
        // Serialize requests and processing across distinct refund rows before reading the order.
        try {
            jdbc.queryForObject("SELECT ORDER_ID FROM ORDERS WHERE ORDER_ID=? FOR UPDATE", String.class, id);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        return orders.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private void recordEvent(OrderEntity order, UserEntity actor, String type, String details) {
        jdbc.update("INSERT INTO ADMIN_ORDER_EVENTS (EVENT_ID,ORDER_ID,EVENT_TYPE,DETAILS,ACTOR_EMAIL,OCCURRED_AT) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID().toString(), order.getOrderId(), type, details, actor.getEmail(), LocalDateTime.now());
    }

    private void queueCustomerNotice(OrderEntity order, String type, String message) {
        jdbc.update("INSERT INTO ADMIN_ORDER_NOTICE_OUTBOX (NOTICE_ID,ORDER_ID,RECIPIENT_EMAIL,RECIPIENT_PHONE,EVENT_TYPE,MESSAGE_TEXT,DELIVERY_STATUS,CREATED_AT) VALUES (?,?,?,?,?,?,'PENDING',?)",
                UUID.randomUUID().toString(), order.getOrderId(), order.getBuyerEmail(), order.getBuyerPhone(),
                type, message, LocalDateTime.now());
    }

    private static String value(Map<String, String> body, String key, String fallback) {
        String candidate = body != null && body.containsKey(key) ? body.get(key) : fallback;
        return candidate == null ? "" : candidate.trim();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
