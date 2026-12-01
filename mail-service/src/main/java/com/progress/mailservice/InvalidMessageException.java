package com.progress.mailservice;

/** The message can never be sent as it is (bad JSON, unknown template, missing values). Not retried. */
public class InvalidMessageException extends RuntimeException {

    public InvalidMessageException(String message) {
        super(message);
    }

    public InvalidMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}
