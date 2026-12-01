package com.progress.mailservice.send;

/** The provider refused the email (bad key, unverified domain, invalid address). Not retried. */
public class PermanentSendException extends RuntimeException {

    public PermanentSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
