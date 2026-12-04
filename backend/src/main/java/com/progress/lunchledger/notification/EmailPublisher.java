package com.progress.lunchledger.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Queues emails for the mail service. */
@Component
@RequiredArgsConstructor
public class EmailPublisher {

    private final ApplicationEventPublisher events;
    private final KafkaEmailForwarder forwarder;

    /**
     * Fire and forget. Inside a transaction the email is held back until the transaction commits
     * ({@link KafkaEmailForwarder}), so a rolled-back change never sends one; a failure is only logged.
     */
    public void publish(EmailMessage email) {
        events.publishEvent(email);
    }

    /**
     * Hands the email to Kafka right away and waits until Kafka has it, for emails the user is waiting on
     * (one-time codes). Call it last inside the transaction: if it throws, the transaction rolls back.
     *
     * @return false if mail is turned off ({@code MAIL_ENABLED=false}), so nothing was sent
     * @throws EmailNotSentException if Kafka did not take the email in time
     */
    public boolean publishNow(EmailMessage email) {
        return forwarder.sendNow(email);
    }
}
