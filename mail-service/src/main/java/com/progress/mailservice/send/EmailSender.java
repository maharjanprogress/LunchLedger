package com.progress.mailservice.send;

public interface EmailSender {

    /**
     * Sends the email or throws: {@link TransientSendException} when trying again later may work,
     * {@link PermanentSendException} when it never will.
     */
    void send(OutgoingEmail email);
}
