package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Append-only account status audit records created by admin account controls. */
@Entity
@Table(name = "ADMIN_ACCOUNT_AUDIT", indexes = {
        @Index(name = "IDX_ADMIN_AUDIT_TARGET", columnList = "TARGET_USER_ID,OCCURRED_AT"),
        @Index(name = "IDX_ADMIN_AUDIT_ACTOR", columnList = "ACTOR_USER_ID,OCCURRED_AT")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminAccountAuditEntity {
    @Id
    @Column(name = "AUDIT_ID", nullable = false, length = 64)
    private String auditId;

    @Column(name = "ACTOR_USER_ID", length = 64)
    private String actorUserId;

    @Column(name = "ACTOR_EMAIL", length = 255)
    private String actorEmail;

    @Column(name = "TARGET_USER_ID", nullable = false, length = 64)
    private String targetUserId;

    @Column(name = "TARGET_EMAIL", length = 255)
    private String targetEmail;

    @Column(name = "ACTION", nullable = false, length = 30)
    private String action;

    @Column(name = "PREVIOUS_STATUS", length = 20)
    private String previousStatus;

    @Column(name = "NEW_STATUS", length = 20)
    private String newStatus;

    @Column(name = "REASON", length = 1000)
    private String reason;

    @Column(name = "OCCURRED_AT", nullable = false)
    private LocalDateTime occurredAt;
}
