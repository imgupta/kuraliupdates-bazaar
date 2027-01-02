package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Deterministic, non-sign-in identity for the run-owned second seller. */
record E2eRollbackOwner(String runId, String suffix, String userId, String sellerId,
                        String email, String phone, String reason) {
    static final String NAME = "E2E Synthetic Rollback Owner";

    static E2eRollbackOwner forRun(String runId) {
        String suffix = UUID.nameUUIDFromBytes(runId.getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "").substring(0, 24).toUpperCase(Locale.ROOT);
        return new E2eRollbackOwner(runId, suffix, "E2E-U2-" + suffix, "E2E-S2-" + suffix,
                "e2e-owner-" + suffix.toLowerCase(Locale.ROOT) + "@example.invalid",
                "000" + suffix.replaceAll("[A-F]", "0"), "E2E rollback owner: " + runId);
    }

    boolean matches(UserEntity user) {
        return user != null && userId.equals(user.getUserId()) && email.equals(user.getEmail())
                && phone.equals(user.getPhone()) && NAME.equals(user.getName())
                && "BUYER".equals(user.getRole()) && "SUSPENDED".equals(user.getAccountStatus())
                && reason.equals(user.getAccountStatusReason()) && Objects.equals(user.getIsAdmin(), 0)
                && Objects.equals(user.getIsVerified(), 0);
    }
}
