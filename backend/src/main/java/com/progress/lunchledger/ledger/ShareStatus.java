package com.progress.lunchledger.ledger;

public enum ShareStatus {
    /** Nothing paid yet. */
    PENDING,
    /** Some, but not all, of the share is covered. */
    PARTIAL,
    /** Fully covered by payments. */
    PAID,
    /** The owner's own food: counts toward spending, never owed. */
    SELF
}
