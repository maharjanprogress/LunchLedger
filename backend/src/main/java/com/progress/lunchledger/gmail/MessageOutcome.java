package com.progress.lunchledger.gmail;

/** What happened to a Gmail message that was looked at. */
public enum MessageOutcome {
    /** A payment was recorded automatically. */
    CREDITED,
    /** Looks like a payment but couldn't be recorded safely; waiting for the owner. */
    REVIEW,
    /** The owner recorded a payment from the review list. */
    RECORDED,
    /** The owner dismissed it from the review list. */
    DISMISSED,
    /** Not a payment for LunchLedger (no keyword, a debit, before setup, ...). */
    IGNORED
}
