package com.progress.lunchledger.gmail;

import com.progress.lunchledger.payment.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A Gmail message that has been looked at, and what came of it. The unique (user, message) key is what
 * guarantees a message is processed once. Ignored messages keep no subject or content.
 */
@Getter
@Setter
@Entity
@Table(name = "gmail_messages")
public class GmailMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "gmail_message_id", nullable = false, length = 64, updatable = false)
    private String gmailMessageId;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column
    private String sender;

    @Column
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MessageOutcome outcome;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private ReviewReason reason;

    @Column(length = 300)
    private String detail;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 40)
    private String username;

    @Column(name = "colleague_id")
    private Long colleagueId;

    @Column(name = "payment_id")
    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentMethod method;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @PrePersist
    void onCreate() {
        processedAt = Instant.now();
    }
}
