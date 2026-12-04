package com.progress.lunchledger.notification;

/** Kafka did not accept an email that the caller waited for. */
public class EmailNotSentException extends RuntimeException {

    public EmailNotSentException(String message, Throwable cause) {
        super(message, cause);
    }
}
