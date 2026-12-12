package com.progress.lunchledger.payment;

/** Where a payment came from. */
public enum PaymentSource {
    /** Typed in by the owner. */
    MANUAL,
    /** Made from a bank or wallet alert in the owner's Gmail, automatically or from the review list. */
    GMAIL
}
