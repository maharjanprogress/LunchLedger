package com.progress.lunchledger.gmail.api;

/** A temporary failure talking to Google (network, 5xx, rate limit). Retried at the next sync. */
public class GmailApiException extends RuntimeException {
    public GmailApiException(String message) {
        super(message);
    }

    public GmailApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
