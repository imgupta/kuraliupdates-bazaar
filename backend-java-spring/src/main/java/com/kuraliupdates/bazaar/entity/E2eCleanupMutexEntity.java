package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Singleton row used to serialize synthetic E2E cleanup transactions. */
@Entity
@Table(name = "E2E_CLEANUP_MUTEX")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class E2eCleanupMutexEntity {
    @Id
    @Column(name = "LOCK_NAME", nullable = false, length = 30)
    private String lockName;
}
