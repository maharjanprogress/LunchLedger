package com.progress.lunchledger.paymentqr;

import com.progress.lunchledger.common.Auditable;
import com.progress.lunchledger.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A bank or wallet QR image the owner shows to people who owe them. The bytes live in {@link QrImageStore}. */
@Getter
@Setter
@Entity
@Table(name = "payment_qr_codes")
public class PaymentQrCode extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    /** e.g. "eSewa", "Nabil Bank" */
    @Column(nullable = false, length = 60)
    private String label;

    /** Optional account name / number, for typing in when scanning fails. */
    @Column(length = 500)
    private String details;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "storage_key", nullable = false, length = 80, updatable = false)
    private String storageKey;
}
