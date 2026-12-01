package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Composite Oracle primary key for a hashed API rate-limit time bucket. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ApiRateLimitBucketId implements Serializable {
    @Column(name = "BUCKET_KEY", nullable = false, length = 64)
    private String bucketKey;

    @Column(name = "WINDOW_START", nullable = false)
    private LocalDateTime windowStart;
}
