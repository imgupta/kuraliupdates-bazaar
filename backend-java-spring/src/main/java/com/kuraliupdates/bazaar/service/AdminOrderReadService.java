package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminOrderReadService {
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<OrderResponse> list(String search, String status) {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String state = status == null ? "" : status.trim();
        return orders.findAll().stream()
                .filter(order -> state.isBlank() || state.equalsIgnoreCase(order.getStatus()))
                .filter(order -> query.isBlank() || List.of(
                        safe(order.getOrderId()), safe(order.getBuyerName()), safe(order.getBuyerPhone()),
                        safe(order.getBuyerEmail()), safe(order.getSeller() == null ? null : order.getSeller().getStoreName()))
                        .stream().anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(query)))
                .sorted(Comparator.comparing(OrderEntity::getPlacedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(String orderId) {
        requireOrder(orderId);
        return jdbc.queryForList(
                "SELECT EVENT_TYPE, DETAILS, ACTOR_EMAIL, OCCURRED_AT FROM ADMIN_ORDER_EVENTS WHERE ORDER_ID=? ORDER BY OCCURRED_AT DESC",
                orderId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> notes(String orderId) {
        requireOrder(orderId);
        return jdbc.queryForList(
                "SELECT NOTE_ID, NOTE_TEXT, CREATED_BY, CREATED_AT FROM ADMIN_ORDER_NOTES WHERE ORDER_ID=? ORDER BY CREATED_AT DESC",
                orderId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> refunds(String orderId) {
        requireOrder(orderId);
        return jdbc.queryForList(
                "SELECT REFUND_ID,AMOUNT,COMMISSION_REFUND_BASIS,STATUS,REASON,TRANSACTION_REFERENCE,REQUESTED_BY,REQUESTED_AT,PROCESSED_BY,PROCESSED_AT FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? ORDER BY REQUESTED_AT DESC",
                orderId);
    }

    private OrderEntity requireOrder(String orderId) {
        return orders.findById(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
