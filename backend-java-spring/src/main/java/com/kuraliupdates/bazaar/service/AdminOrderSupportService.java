package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminOrderSupportService {
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;

    @Transactional
    public OrderResponse updateDetails(String orderId, Map<String, String> body, UserEntity actor) {
        OrderEntity order = orders.findLockedByOrderId(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        String name = value(body, "buyerName", order.getBuyerName());
        String phone = asciiDigitsOnly(value(body, "buyerPhone", order.getBuyerPhone()));
        String email = value(body, "buyerEmail", order.getBuyerEmail()).toLowerCase(Locale.ROOT);
        String address = value(body, "deliveryAddress", order.getDeliveryAddress());
        String locality = value(body, "deliveryLocality", order.getDeliveryLocality());
        if (name.isBlank() || name.length() > 150 || !isTenAsciiDigits(phone)
                || (!email.isBlank() && !validEmail(email))
                || address.isBlank() || address.length() > 500 || locality.isBlank() || locality.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Check customer name, 10-digit mobile, email and delivery address.");
        }
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(order.getBuyerName(), name)) { order.setBuyerName(name); changed.add("buyerName"); }
        if (!Objects.equals(order.getBuyerPhone(), phone)) { order.setBuyerPhone(phone); changed.add("buyerPhone"); }
        if (!Objects.equals(order.getBuyerEmail(), email)) { order.setBuyerEmail(email); changed.add("buyerEmail"); }
        if (!Objects.equals(order.getDeliveryAddress(), address)) { order.setDeliveryAddress(address); changed.add("deliveryAddress"); }
        if (!Objects.equals(order.getDeliveryLocality(), locality)) { order.setDeliveryLocality(locality); changed.add("deliveryLocality"); }
        order.setUpdatedAt(LocalDateTime.now());
        OrderEntity saved = orders.save(order);
        if (!changed.isEmpty()) {
            String details = "Updated: " + String.join(", ", changed);
            jdbc.update("""
                    INSERT INTO ADMIN_ACCOUNT_AUDIT
                      (AUDIT_ID, ACTOR_USER_ID, ACTOR_EMAIL, TARGET_USER_ID, TARGET_EMAIL,
                       ACTION, PREVIOUS_STATUS, NEW_STATUS, REASON, OCCURRED_AT)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(),
                    order.getOrderId(), order.getBuyerEmail(), "ORDER_DETAILS_UPDATE", order.getStatus(),
                    order.getStatus(), details, LocalDateTime.now());
            jdbc.update("INSERT INTO ADMIN_ORDER_EVENTS (EVENT_ID,ORDER_ID,EVENT_TYPE,DETAILS,ACTOR_EMAIL,OCCURRED_AT) VALUES (?,?,?,?,?,?)",
                    UUID.randomUUID().toString(), saved.getOrderId(), "ORDER_DETAILS_UPDATED", details,
                    actor.getEmail(), LocalDateTime.now());
            jdbc.update("INSERT INTO ADMIN_ORDER_NOTICE_OUTBOX (NOTICE_ID,ORDER_ID,RECIPIENT_EMAIL,RECIPIENT_PHONE,EVENT_TYPE,MESSAGE_TEXT,DELIVERY_STATUS,CREATED_AT) VALUES (?,?,?,?,?,?,'PENDING',?)",
                    UUID.randomUUID().toString(), saved.getOrderId(), saved.getBuyerEmail(), saved.getBuyerPhone(),
                    "ORDER_UPDATED", "Your KuraliUpdates order " + orderId
                            + " delivery/contact details were updated by support.", LocalDateTime.now());
        }
        return OrderResponse.from(saved);
    }

    @Transactional
    public Map<String, Object> addInternalNote(String orderId, Map<String, String> body, UserEntity actor) {
        OrderEntity order = orders.findById(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        String note = value(body, "note", "");
        if (note.isBlank() || note.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note must contain 1–2000 characters.");
        }
        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO ADMIN_ORDER_NOTES (NOTE_ID,ORDER_ID,NOTE_TEXT,CREATED_BY,CREATED_AT) VALUES (?,?,?,?,?)",
                id, orderId, note, actor.getEmail(), now);
        jdbc.update("INSERT INTO ADMIN_ORDER_EVENTS (EVENT_ID,ORDER_ID,EVENT_TYPE,DETAILS,ACTOR_EMAIL,OCCURRED_AT) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID().toString(), order.getOrderId(), "INTERNAL_NOTE_ADDED",
                "Internal support note added", actor.getEmail(), now);
        return Map.of("noteId", id, "note", note, "createdBy", actor.getEmail(), "createdAt", now);
    }


    private static String asciiDigitsOnly(String value) {
        StringBuilder digits = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current >= '0' && current <= '9') digits.append(current);
        }
        return digits.toString();
    }

    private static boolean isTenAsciiDigits(String value) {
        if (value.length() != 10) return false;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current < '0' || current > '9') return false;
        }
        return true;
    }

    private static String value(Map<String, String> body, String key, String fallback) {
        String candidate = body != null && body.containsKey(key) ? body.get(key) : fallback;
        return candidate == null ? "" : candidate.trim();
    }

    private static boolean validEmail(String email) {
        if (email == null || email.isBlank() || email.length() > 254) return false;
        int at = email.indexOf('@');
        return at > 0 && at == email.lastIndexOf('@') && at < email.length() - 3
                && email.indexOf('.', at + 2) > at + 1
                && email.charAt(email.length() - 1) != '.'
                && email.chars().noneMatch(Character::isWhitespace);
    }

}
