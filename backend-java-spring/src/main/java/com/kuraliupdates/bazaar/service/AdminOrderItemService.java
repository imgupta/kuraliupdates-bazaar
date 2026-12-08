package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminOrderItemService {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final JdbcTemplate jdbc;

    @Transactional
    public OrderResponse updateItems(String orderId, Map<String, Object> body, UserEntity actor) {
        OrderEntity order = orders.findLockedByOrderId(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!Set.of("PLACED", "ACCEPTED_BY_SELLER").contains(safe(order.getStatus()).toUpperCase(Locale.ROOT))
                || order.getDeliveryAgent() != null || order.getCombinedDeliveryBatchId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Items can only be changed before fulfilment and rider assignment.");
        }
        Object raw = body == null ? null : body.get("items");
        if (!(raw instanceof List<?> requested) || requested.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide at least one item and quantity.");
        }
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (Object row : requested) {
            if (!(row instanceof Map<?, ?> item) || item.get("itemId") == null
                    || !(item.get("quantity") instanceof Number number)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each item needs itemId and quantity.");
            }
            int quantity;
            try {
                quantity = new BigDecimal(number.toString()).intValueExact();
            } catch (ArithmeticException | NumberFormatException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be a whole number between 1 and 999.");
            }
            if (quantity < 1 || quantity > 999) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be between 1 and 999.");
            }
            String itemId = String.valueOf(item.get("itemId"));
            if (quantities.putIfAbsent(itemId, quantity) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each order item can be supplied only once.");
            }
        }
        if (quantities.size() != order.getItems().size()
                || order.getItems().stream().anyMatch(item -> !quantities.containsKey(item.getItemId()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only quantities of existing order items can be changed.");
        }

        BigDecimal oldSubtotal = order.getSubtotal() == null ? BigDecimal.ZERO : order.getSubtotal();
        Map<String, Integer> stockDeltas = new TreeMap<>();
        for (OrderItemEntity item : order.getItems()) {
            stockDeltas.merge(item.getProduct().getProductId(),
                    quantities.get(item.getItemId()) - item.getQuantity(), Integer::sum);
        }
        for (var entry : stockDeltas.entrySet()) {
            if (entry.getValue() == 0) continue;
            ProductEntity product = products.findLockedByProductId(entry.getKey()).orElseThrow();
            int available = product.getStock() == null ? 0 : product.getStock();
            if (entry.getValue() > available) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock for " + product.getTitle());
            }
            product.setStock(available - entry.getValue());
            products.save(product);
        }

        BigDecimal newSubtotal = BigDecimal.ZERO;
        for (OrderItemEntity item : order.getItems()) {
            int quantity = quantities.get(item.getItemId());
            item.setQuantity(quantity);
            BigDecimal unitPrice = item.getNegotiatedPrice() != null ? item.getNegotiatedPrice() : item.getUnitPrice();
            item.setTotalPrice(unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP));
            newSubtotal = newSubtotal.add(item.getTotalPrice());
        }
        BigDecimal delta = newSubtotal.subtract(oldSubtotal);
        order.setSubtotal(newSubtotal);
        order.setTotalAmount((order.getTotalAmount() == null ? oldSubtotal : order.getTotalAmount())
                .add(delta).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        order.setUpdatedAt(LocalDateTime.now());
        OrderEntity saved = orders.save(order);
        String details = "Order quantities updated; subtotal " + oldSubtotal + " -> " + newSubtotal;
        recordEvent(saved, actor, "ITEMS_UPDATED", details);
        queueCustomerNotice(saved, "ORDER_UPDATED",
                "Your KuraliUpdates order " + orderId + " was updated by support. Revised total: ₹" + saved.getTotalAmount());
        return OrderResponse.from(saved);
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

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
