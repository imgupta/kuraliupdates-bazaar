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

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminOrderSupportService {
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;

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

    private static String value(Map<String, String> body, String key, String fallback) {
        String candidate = body != null && body.containsKey(key) ? body.get(key) : fallback;
        return candidate == null ? "" : candidate.trim();
    }
}
