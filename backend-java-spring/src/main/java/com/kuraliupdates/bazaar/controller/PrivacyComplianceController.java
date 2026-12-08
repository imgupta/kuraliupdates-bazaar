package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.PrivacyComplianceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class PrivacyComplianceController {
    private final PrivacyComplianceService privacy;

    @GetMapping("/privacy/notice-metadata")
    public Map<String, Object> noticeMetadata() {
        return privacy.noticeMetadata();
    }

    @PostMapping("/me/privacy/notice-acknowledgement")
    public Map<String, Object> acknowledge(@RequestBody Map<String, String> body, Authentication auth) {
        UserEntity user = currentUser(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy acknowledgement is required");
        return privacy.acknowledge(user.getUserId(), body);
    }

    @PostMapping("/me/privacy/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createRequest(@RequestBody Map<String, String> body, Authentication auth) {
        UserEntity user = currentUser(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy request details are required");
        return privacy.createRequest(user.getUserId(), body);
    }

    @GetMapping("/me/privacy/requests")
    public List<Map<String, Object>> mine(Authentication auth) {
        UserEntity user = currentUser(auth);
        return privacy.mine(user.getUserId());
    }

    @GetMapping("/admin/privacy/requests")
    public List<Map<String, Object>> queue(@RequestParam(defaultValue = "OPEN") String status, Authentication auth) {
        requireAdmin(auth);
        return privacy.queue(status);
    }

    @PutMapping("/admin/privacy/requests/{id}")
    public Map<String, Object> update(@PathVariable String id, @RequestBody Map<String, String> body,
            Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Privacy request update is required");
        return privacy.update(id, body, admin.getUserId());
    }

    @GetMapping("/admin/compliance/requirements")
    public Map<String, String> config(Authentication auth) {
        requireAdmin(auth);
        return privacy.config();
    }

    @PutMapping("/admin/compliance/requirements")
    public Map<String, Object> configure(@RequestBody Map<String, String> values, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        if (values == null || values.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one compliance setting is required");
        return privacy.configure(values, admin.getUserId());
    }

    private UserEntity currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated account required");
        }
        return user;
    }

    private UserEntity requireAdmin(Authentication authentication) {
        UserEntity user = currentUser(authentication);
        if (!"ADMIN".equalsIgnoreCase(user.getRole()) && !Integer.valueOf(1).equals(user.getIsAdmin())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
        return user;
    }
}
