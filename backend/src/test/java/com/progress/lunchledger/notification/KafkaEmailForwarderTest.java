package com.progress.lunchledger.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.progress.lunchledger.config.AppProperties;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KafkaEmailForwarderTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private static final EmailMessage EMAIL = new EmailMessage("m-1", "friend-request-received", "ram@gmail.com",
            Map.of("actorName", "Asha Shrestha"), Instant.parse("2026-12-01T06:15:00Z"));

    private KafkaEmailForwarder forwarder(boolean enabled) {
        return new KafkaEmailForwarder(kafka, json, new AppProperties(null, null, null, null, null, null,
                new AppProperties.Mail(enabled, "email.send"), null, null, null));
    }

    @Test
    void publishesJsonKeyedByRecipient() throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        forwarder(true).forward(EMAIL);

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("email.send"), eq("ram@gmail.com"), value.capture());
        assertThat(json.readTree(value.getValue())).isEqualTo(json.readTree("""
                {"id":"m-1","template":"friend-request-received","to":"ram@gmail.com",
                 "data":{"actorName":"Asha Shrestha"},"createdAt":"2026-12-01T06:15:00Z"}
                """));
    }

    @Test
    void doesNothingWhenDisabled() {
        forwarder(false).forward(EMAIL);

        verifyNoInteractions(kafka);
    }

    @Test
    void kafkaFailuresAreSwallowed() {
        when(kafka.send(anyString(), anyString(), any())).thenThrow(new TimeoutException("Kafka is down"));

        assertThatCode(() -> forwarder(true).forward(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void sendNowWaitsForKafka() {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));

        assertThat(forwarder(true).sendNow(EMAIL)).isTrue();
        verify(kafka).send(eq("email.send"), eq("ram@gmail.com"), anyString());
    }

    @Test
    void sendNowReportsAFailedSend() {
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new TimeoutException("Kafka is down")));

        assertThatThrownBy(() -> forwarder(true).sendNow(EMAIL))
                .isInstanceOf(EmailNotSentException.class)
                .hasMessageContaining("Kafka is down");
    }

    @Test
    void sendNowReportsAKafkaThatCantBeReached() {
        when(kafka.send(anyString(), anyString(), any())).thenThrow(new TimeoutException("Kafka is down"));

        assertThatThrownBy(() -> forwarder(true).sendNow(EMAIL)).isInstanceOf(EmailNotSentException.class);
    }

    @Test
    void sendNowSendsNothingWhenDisabled() {
        assertThat(forwarder(false).sendNow(EMAIL)).isFalse();
        verifyNoInteractions(kafka);
    }
}
