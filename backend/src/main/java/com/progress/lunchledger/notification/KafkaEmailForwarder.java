package com.progress.lunchledger.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.progress.lunchledger.config.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Hands emails to Kafka. {@link #forward} takes queued emails once the transaction that queued them has
 * committed; it runs on a background thread and never throws: if Kafka is unreachable the email is logged
 * and dropped, and the user's request is not slowed down or failed by it. {@link #sendNow} is for emails
 * the user is waiting on: it waits for Kafka and reports a failure.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class KafkaEmailForwarder {

    /** How long a user waits for Kafka to take an email they asked for, on top of max.block.ms. */
    private static final long SEND_NOW_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper objectMapper;
    private final AppProperties props;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void forward(EmailMessage email) {
        AppProperties.Mail mail = props.mail();
        if (!mail.enabled()) {
            log.debug("Mail is disabled; not queueing {} email {}", email.template(), email.id());
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(email);
            kafka.send(mail.topic(), email.to(), json).whenComplete((result, ex) -> {
                if (ex != null) {
                    log.warn("Could not queue {} email {}: {}", email.template(), email.id(),
                            NestedExceptionUtils.getMostSpecificCause(ex).getMessage());
                } else {
                    log.debug("Queued {} email {}", email.template(), email.id());
                }
            });
        } catch (JsonProcessingException | RuntimeException ex) {
            log.warn("Could not queue {} email {}: {}", email.template(), email.id(), ex.getMessage());
        }
    }

    /** Public so the @Async proxy of this class passes the call through. */
    public boolean sendNow(EmailMessage email) {
        AppProperties.Mail mail = props.mail();
        if (!mail.enabled()) {
            return false;
        }
        try {
            String json = objectMapper.writeValueAsString(email);
            kafka.send(mail.topic(), email.to(), json).get(SEND_NOW_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.debug("Queued {} email {}", email.template(), email.id());
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw notSent(email, ex);
        } catch (ExecutionException ex) {
            throw notSent(email, ex.getCause() == null ? ex : ex.getCause());
        } catch (JsonProcessingException | TimeoutException | RuntimeException ex) {
            throw notSent(email, ex);
        }
    }

    private static EmailNotSentException notSent(EmailMessage email, Throwable cause) {
        String reason = NestedExceptionUtils.getMostSpecificCause(cause).getMessage();
        log.warn("Could not queue {} email {}: {}", email.template(), email.id(), reason);
        return new EmailNotSentException("Could not queue " + email.template() + " email: " + reason, cause);
    }
}
