package com.progress.lunchledger.gmail;

/** Why a message wasn't credited automatically. */
public enum ReviewReason {
    // Sent to review
    UNVERIFIED_SENDER,
    NOT_A_CREDIT,
    UNCLEAR_DIRECTION,
    UNKNOWN_CURRENCY,
    WRONG_CURRENCY,
    NO_AMOUNT,
    AMBIGUOUS_AMOUNT,
    INVALID_AMOUNT,
    OVER_LIMIT,
    NO_USERNAME,
    UNKNOWN_USERNAME,
    MULTIPLE_USERNAMES,
    NO_REMARKS,
    UNREADABLE,
    // Ignored
    NO_KEYWORD,
    NOT_MONITORED,
    BEFORE_SETUP
}
