package com.progress.mailservice.send;

/** Sending failed for now (network, provider down, rate limit). The message is retried. */
public class TransientSendException extends RuntimeException {

    public TransientSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
