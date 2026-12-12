package com.progress.lunchledger.gmail;

import com.progress.lunchledger.payment.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An alert sender to read, e.g. a bank's transaction alert address. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "gmail_senders")
public class GmailSender {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id")
    private GmailConnection connection;

    /** Lower-cased email address; compared exactly with the From address. */
    @Column(nullable = false)
    private String address;

    /** Method given to payments recorded from this sender's alerts. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    /** False if this sender's alerts never show the payer's remarks: its credits then always go to review. */
    @Column(name = "includes_remarks", nullable = false)
    private boolean includesRemarks = true;

    public GmailSender(GmailConnection connection, String address, PaymentMethod method, boolean includesRemarks) {
        this.connection = connection;
        this.address = address;
        this.method = method;
        this.includesRemarks = includesRemarks;
    }
}
