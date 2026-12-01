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

/**
 * Hands queued emails to Kafka once the transaction that queued them has committed. It runs on a
 * background thread and never throws: if Kafka is unreachable the email is logged and dropped, and the
 * user's request is not slowed down or failed by it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class KafkaEmailForwarder {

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
}
