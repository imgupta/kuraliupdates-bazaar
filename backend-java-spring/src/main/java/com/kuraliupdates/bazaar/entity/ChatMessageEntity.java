package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Message and offer event within a negotiation chat. */
@Entity
@Table(name = "CHAT_MESSAGES", indexes = {
        @Index(name = "IDX_MSG_CHAT", columnList = "CHAT_ID"),
        @Index(name = "IDX_MSG_CHAT_CREATED", columnList = "CHAT_ID,CREATED_AT")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessageEntity {
    @Id
    @Column(name = "MESSAGE_ID", nullable = false, length = 64)
    private String messageId;

    @Column(name = "CHAT_ID", nullable = false, length = 64)
    private String chatId;

    @Column(name = "SENDER_ROLE", nullable = false, length = 20)
    private String senderRole;

    @Column(name = "SENDER_NAME", nullable = false, length = 150)
    private String senderName;

    @Lob
    @Column(name = "MESSAGE_TEXT", nullable = false)
    private String messageText;

    @Column(name = "OFFER_PRICE", precision = 10, scale = 2)
    private BigDecimal offerPrice;

    @Column(name = "OFFER_STATUS", length = 20)
    private String offerStatus;

    @Column(name = "CREATED_AT")
    private LocalDateTime createdAt;
}
