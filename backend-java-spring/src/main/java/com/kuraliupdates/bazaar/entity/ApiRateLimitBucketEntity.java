package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** JPA-owned definition of the Oracle-backed API rate-limit bucket table. */
@Entity
@Table(name = "API_RATE_LIMIT_BUCKETS", indexes = {
        @Index(name = "IDX_API_RATE_LIMIT_EXPIRES", columnList = "EXPIRES_AT")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiRateLimitBucketEntity {
    @EmbeddedId
    private ApiRateLimitBucketId id;

    @Column(name = "REQUEST_COUNT", nullable = false)
    @Builder.Default
    private Integer requestCount = 0;

    @Column(name = "EXPIRES_AT", nullable = false)
    private LocalDateTime expiresAt;
}
