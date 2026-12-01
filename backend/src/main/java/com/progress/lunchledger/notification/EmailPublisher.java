package com.progress.lunchledger.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Queues emails for the mail service. Inside a transaction the email is held back until the
 * transaction commits ({@link KafkaEmailForwarder}), so a rolled-back change never sends one.
 */
@Component
@RequiredArgsConstructor
public class EmailPublisher {

    private final ApplicationEventPublisher events;

    public void publish(EmailMessage email) {
        events.publishEvent(email);
    }
}
