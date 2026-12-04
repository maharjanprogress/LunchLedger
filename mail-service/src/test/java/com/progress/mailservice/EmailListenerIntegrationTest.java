package com.progress.mailservice;

import com.progress.mailservice.send.EmailSender;
import com.progress.mailservice.send.OutgoingEmail;
import com.progress.mailservice.send.PermanentSendException;
import com.progress.mailservice.send.TransientSendException;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** The whole path through a real (embedded) Kafka broker: listener, retries and the dead-letter topic. */
@SpringBootTest(properties = {
        "mail.retry.initial-interval=50ms",
        "mail.retry.max-interval=100ms",
        "mail.retry.max-retries=2",
})
@EmbeddedKafka(partitions = 1, topics = {"email.send", "email.send.DLT"},
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class EmailListenerIntegrationTest {

    private static final String TOPIC = "email.send";
    private static final String DLT = "email.send.DLT";

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private EmbeddedKafkaBroker broker;

    @MockitoBean
    private EmailSender sender;

    private Consumer<String, String> deadLetters;

    @BeforeEach
    void setUp() {
        reset(sender);
        Map<String, Object> props = KafkaTestUtils.consumerProps("dlt-reader-" + UUID.randomUUID(), "false", broker);
        deadLetters = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        // Start at the end: earlier tests' dead letters are already on the topic.
        broker.consumeFromAnEmbeddedTopic(deadLetters, true, DLT);
    }

    @AfterEach
    void tearDown() {
        deadLetters.close();
    }

    private static String message(String id, String to) {
        return """
                {"id":"%s","template":"friend-request-received","to":"%s","createdAt":"2026-12-01T06:15:00Z",
                 "data":{"recipientName":"Ram Thapa","actorId":"7","actorName":"Asha Shrestha","actorUsername":"asha",
                         "actionUrl":"https://lunch.progress.com.np/friends","appUrl":"https://lunch.progress.com.np"}}
                """.formatted(id, to);
    }

    @Test
    void sendsARenderedEmail() {
        kafka.send(TOPIC, "ram@gmail.com", message("m-1", "ram@gmail.com"));

        ArgumentCaptor<OutgoingEmail> sent = ArgumentCaptor.forClass(OutgoingEmail.class);
        verify(sender, timeout(10_000)).send(sent.capture());
        OutgoingEmail email = sent.getValue();
        assertThat(email.idempotencyKey()).isEqualTo("m-1");
        assertThat(email.from()).isEqualTo("LunchLedger <noreply@progress.com.np>");
        assertThat(email.to()).isEqualTo("ram@gmail.com");
        assertThat(email.subject()).isEqualTo("Asha Shrestha sent you a friend request");
        assertThat(email.html()).contains("Review request");
        assertThat(email.text()).contains("https://lunch.progress.com.np/friends");
    }

    @Test
    void retriesTemporaryFailures() {
        doThrow(new TransientSendException("Resend answered 503", null))
                .doThrow(new TransientSendException("Resend answered 503", null))
                .doNothing()
                .when(sender).send(any());

        kafka.send(TOPIC, "ram@gmail.com", message("m-2", "ram@gmail.com"));

        verify(sender, timeout(10_000).times(3)).send(any());
    }

    @Test
    void parksPermanentFailuresOnTheDeadLetterTopicWithoutRetrying() {
        doThrow(new PermanentSendException("Resend answered 403: domain is not verified", null))
                .when(sender).send(any());

        kafka.send(TOPIC, "ram@gmail.com", message("m-3", "ram@gmail.com"));

        ConsumerRecord<String, String> parked = KafkaTestUtils.getSingleRecord(deadLetters, DLT, Duration.ofSeconds(10));
        assertThat(parked.value()).contains("\"id\":\"m-3\"");
        verify(sender, times(1)).send(any());
    }

    @Test
    void parksMessagesThatAreNotJson() {
        kafka.send(TOPIC, "x", "not json at all");

        ConsumerRecord<String, String> parked = KafkaTestUtils.getSingleRecord(deadLetters, DLT, Duration.ofSeconds(10));
        assertThat(parked.value()).isEqualTo("not json at all");
        verify(sender, never()).send(any());
    }

    @Test
    void skipsReservedAddresses() {
        doNothing().when(sender).send(any());

        kafka.send(TOPIC, "progress@lunchledger.local", message("m-4", "progress@lunchledger.local"));
        kafka.send(TOPIC, "ram@gmail.com", message("m-5", "ram@gmail.com"));

        // The second message proves the first was handled (one partition, in order) without being sent.
        ArgumentCaptor<OutgoingEmail> sent = ArgumentCaptor.forClass(OutgoingEmail.class);
        verify(sender, timeout(10_000)).send(sent.capture());
        verify(sender, after(500).times(1)).send(any());
        assertThat(sent.getValue().idempotencyKey()).isEqualTo("m-5");
    }

    @Test
    void skipsCodesThatHaveExpired() {
        doNothing().when(sender).send(any());
        String expired = """
                {"id":"m-6","template":"email-verification","to":"ram@gmail.com","createdAt":"2026-12-01T06:15:00Z",
                 "data":{"recipientName":"Ram Thapa","code":"123456","expiresInMinutes":"10",
                         "expiresAt":"2026-12-01T06:25:00Z","appUrl":"https://lunch.progress.com.np"}}
                """;
        String fresh = expired.replace("m-6", "m-7").replace("2026-12-01T06:25:00Z", "2999-01-01T00:00:00Z");

        kafka.send(TOPIC, "ram@gmail.com", expired);
        kafka.send(TOPIC, "ram@gmail.com", fresh);

        ArgumentCaptor<OutgoingEmail> sent = ArgumentCaptor.forClass(OutgoingEmail.class);
        verify(sender, timeout(10_000)).send(sent.capture());
        verify(sender, after(500).times(1)).send(any());
        assertThat(sent.getValue().idempotencyKey()).isEqualTo("m-7");
        assertThat(sent.getValue().subject()).isEqualTo("123456 is your LunchLedger verification code");
    }
}
