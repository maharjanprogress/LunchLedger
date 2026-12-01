package com.progress.mailservice.config;

import com.progress.mailservice.InvalidMessageException;
import com.progress.mailservice.send.PermanentSendException;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Slf4j
@Configuration
public class KafkaConfig {

    /** One broker and a handful of emails a day: a single partition keeps the order and costs nothing. */
    @Bean
    NewTopic emailTopic(MailProperties props) {
        return TopicBuilder.name(props.topic()).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic emailDeadLetterTopic(MailProperties props) {
        return TopicBuilder.name(props.deadLetterTopic()).partitions(1).replicas(1).build();
    }

    /**
     * Temporary failures are retried with exponential back-off; invalid messages and permanent Resend
     * errors are not. Either way the message then goes, unchanged, to the dead-letter topic.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template, MailProperties props) {
        // Named explicitly: the library's default suffix has changed between versions (".DLT" / "-dlt").
        // Partition -1 lets Kafka choose, so the DLT never needs as many partitions as the main topic.
        var deadLetters = new DeadLetterPublishingRecoverer(template,
                (record, ex) -> new TopicPartition(props.deadLetterTopic(), -1));
        MailProperties.Retry retry = props.retry();
        var backOff = new ExponentialBackOffWithMaxRetries(retry.maxRetries());
        backOff.setInitialInterval(retry.initialInterval().toMillis());
        backOff.setMultiplier(retry.multiplier());
        backOff.setMaxInterval(retry.maxInterval().toMillis());

        var handler = new DefaultErrorHandler((record, ex) -> {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            log.error("Email message at {}-{}@{} moved to {}: {}", record.topic(), record.partition(), record.offset(),
                    props.deadLetterTopic(), cause.getMessage());
            deadLetters.accept(record, ex);
        }, backOff);
        handler.addNotRetryableExceptions(InvalidMessageException.class, PermanentSendException.class);
        return handler;
    }
}
