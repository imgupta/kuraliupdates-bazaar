package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Bargain conversation header, including the current lifecycle and E2E ownership fields. */
@Entity
@Table(name = "NEGOTIATION_CHATS", indexes = {
        @Index(name = "IDX_CHAT_SELLER", columnList = "SELLER_ID"),
        @Index(name = "IDX_CHAT_PROD", columnList = "PRODUCT_ID"),
        @Index(name = "IDX_CHAT_BUYER", columnList = "BUYER_EMAIL"),
        @Index(name = "IDX_CHAT_SELLER_UPDATED", columnList = "SELLER_ID,LAST_UPDATED"),
        @Index(name = "IDX_CHAT_BUYER_UPDATED", columnList = "BUYER_EMAIL,LAST_UPDATED"),
        @Index(name = "IDX_NEG_CHATS_E2E_RUN", columnList = "E2E_RUN_ID"),
        @Index(name = "IDX_CHAT_STATUS_EXPIRY", columnList = "BARGAIN_STATUS,EXPIRES_AT")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NegotiationChatEntity {
    @jakarta.persistence.Id
    @Column(name = "CHAT_ID", nullable = false, length = 64)
    private String chatId;

    @Column(name = "PRODUCT_ID", nullable = false, length = 64)
    private String productId;

    @Column(name = "SELLER_ID", nullable = false, length = 64)
    private String sellerId;

    @Column(name = "BUYER_NAME", nullable = false, length = 150)
    private String buyerName;

    @Column(name = "BUYER_EMAIL", nullable = false, length = 255)
    private String buyerEmail;

    @Column(name = "CURRENT_AGREED_PRICE", precision = 10, scale = 2)
    private BigDecimal currentAgreedPrice;

    @Column(name = "LAST_UPDATED")
    private LocalDateTime lastUpdated;

    @Column(name = "E2E_RUN_ID", length = 80)
    private String e2eRunId;

    @Column(name = "BARGAIN_STATUS", nullable = false, length = 24)
    @Builder.Default
    private String bargainStatus = "PENDING_SELLER";

    @Column(name = "EXPIRES_AT")
    private LocalDateTime expiresAt;

    @Column(name = "CLOSED_AT")
    private LocalDateTime closedAt;
}
