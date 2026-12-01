package com.progress.mailservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.progress.mailservice.config.MailProperties;
import com.progress.mailservice.send.EmailSender;
import com.progress.mailservice.send.OutgoingEmail;
import com.progress.mailservice.template.EmailRenderer;
import com.progress.mailservice.template.EmailTemplate;
import com.progress.mailservice.template.RenderedEmail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Reads email requests from Kafka and sends them. Exceptions decide what happens next (see KafkaConfig):
 * {@link InvalidMessageException} and permanent send errors go straight to the dead-letter topic, anything
 * else is retried with back-off first.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailListener {

    private final ObjectMapper objectMapper;
    private final EmailRenderer renderer;
    private final EmailSender sender;
    private final MailProperties props;

    /** Values arrive as JSON text, so a message that isn't valid JSON still reaches the DLT unchanged. */
    @KafkaListener(topics = "${mail.topic}")
    public void onMessage(String payload) {
        handle(parse(payload));
    }

    void handle(EmailMessage message) {
        if (message.id() == null || message.id().isBlank()) {
            throw new InvalidMessageException("Email message has no id");
        }
        EmailTemplate template = EmailTemplate.fromKey(message.template());
        if (!Recipients.isValid(message.to())) {
            throw new InvalidMessageException("Email " + message.id() + " has an invalid recipient address");
        }
        if (Recipients.isUndeliverable(message.to())) {
            log.info("Skipping {} email {}: {} can't receive mail", template.key(), message.id(),
                    Recipients.mask(message.to()));
            return;
        }
        RenderedEmail email = renderer.render(template, message.data());
        sender.send(new OutgoingEmail(message.id(), template.key(), props.from(), message.to(),
                email.subject(), email.html(), email.text()));
    }

    private EmailMessage parse(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new InvalidMessageException("Empty email message");
        }
        try {
            return objectMapper.readValue(payload, EmailMessage.class);
        } catch (JsonProcessingException e) {
            throw new InvalidMessageException("Email message is not valid JSON: " + e.getOriginalMessage(), e);
        }
    }
}
