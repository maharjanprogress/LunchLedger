package com.progress.lunchledger.gmail.api;

/** Google rejected the grant (revoked, expired, or the Gmail scope is missing): the user must reconnect. */
public class GmailAuthException extends RuntimeException {
    public GmailAuthException(String message) {
        super(message);
    }
}
