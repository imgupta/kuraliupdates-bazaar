package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminOrderFulfillmentService {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final JdbcTemplate jdbc;

    @Transactional
    public OrderResponse cancel(String orderId, Map<String, String> body, UserEntity actor) {
        OrderEntity snapshot = orders.findById(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        List<OrderEntity> group = snapshot.getCheckoutGroupId() == null || snapshot.getCheckoutGroupId().isBlank()
                ? List.of(orders.findLockedByOrderId(orderId).orElseThrow())
                : orders.findLockedByCheckoutGroupId(snapshot.getCheckoutGroupId());
        if (group.isEmpty() || group.stream().noneMatch(order -> orderId.equals(order.getOrderId()))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        for (OrderEntity order : group) {
            if ("CANCELLED".equalsIgnoreCase(order.getStatus())) continue;
            if (!Set.of("PLACED", "ACCEPTED_BY_SELLER").contains(safe(order.getStatus()).toUpperCase(Locale.ROOT))
                    || !"COD".equalsIgnoreCase(order.getPaymentMethod())
                    || "PAID".equalsIgnoreCase(order.getPaymentStatus())
                    || order.getDeliveryAgent() != null || order.getCombinedDeliveryBatchId() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This checkout can only be cancelled before fulfilment, delivery assignment and payment collection.");
            }
            if (order.getItems() == null || order.getItems().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Order inventory items are unavailable; cancellation was not applied.");
            }
        }
        Map<String, Integer> restore = new TreeMap<>();
        for (OrderEntity order : group) {
            if ("CANCELLED".equalsIgnoreCase(order.getStatus())) continue;
            for (var item : order.getItems()) {
                restore.merge(item.getProduct().getProductId(), item.getQuantity(), Math::addExact);
            }
        }
        for (var entry : restore.entrySet()) {
            ProductEntity product = products.findLockedByProductId(entry.getKey()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.CONFLICT, "Product inventory could not be locked."));
            product.setStock(Math.addExact(product.getStock() == null ? 0 : product.getStock(), entry.getValue()));
            products.save(product);
        }
        LocalDateTime now = LocalDateTime.now();
        for (OrderEntity order : group) {
            if ("CANCELLED".equalsIgnoreCase(order.getStatus())) continue;
            order.setStatus("CANCELLED");
            order.setFulfilmentStatus("CANCELLED");
            order.setUpdatedAt(now);
            String reason = body == null ? "Cancelled by administrator"
                    : body.getOrDefault("reason", "Cancelled by administrator");
            audit(actor, order, "ORDER_CANCELLED", reason);
            recordEvent(order, actor, "ORDER_CANCELLED", reason);
            queueCustomerNotice(order, "ORDER_CANCELLED",
                    "Your KuraliUpdates order " + order.getOrderId() + " has been cancelled.");
        }
        orders.saveAll(group);
        return OrderResponse.from(group.stream()
                .filter(order -> orderId.equals(order.getOrderId())).findFirst().orElseThrow());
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

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
