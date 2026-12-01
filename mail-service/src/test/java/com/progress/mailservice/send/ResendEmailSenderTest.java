package com.progress.mailservice.send;

import com.progress.mailservice.config.MailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ResendEmailSenderTest {

    private static final OutgoingEmail EMAIL = new OutgoingEmail("a1b2c3", "friend-request-received",
            "LunchLedger <noreply@progress.com.np>", "ram@gmail.com", "Asha sent you a friend request",
            "<p>Hi</p>", "Hi");

    private MockRestServiceServer server;
    private ResendEmailSender sender;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        sender = new ResendEmailSender(builder, new MailProperties.Resend("re_test_key", "https://api.resend.com",
                Duration.ofSeconds(5), Duration.ofSeconds(15)));
    }

    @Test
    void postsTheEmailWithItsIdempotencyKey() {
        server.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer re_test_key"))
                .andExpect(header("Idempotency-Key", "a1b2c3"))
                .andExpect(jsonPath("$.from").value("LunchLedger <noreply@progress.com.np>"))
                .andExpect(jsonPath("$.to[0]").value("ram@gmail.com"))
                .andExpect(jsonPath("$.subject").value("Asha sent you a friend request"))
                .andExpect(jsonPath("$.html").value("<p>Hi</p>"))
                .andExpect(jsonPath("$.text").value("Hi"))
                .andExpect(jsonPath("$.tags[0].name").value("template"))
                .andExpect(jsonPath("$.tags[0].value").value("friend-request-received"))
                .andRespond(withSuccess("{\"id\":\"49a3999c\"}", MediaType.APPLICATION_JSON));

        sender.send(EMAIL);

        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 409, 500, 503})
    void temporaryFailuresAreRetried(int status) {
        server.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.valueOf(status)).body("{\"message\":\"later\"}"));

        assertThatThrownBy(() -> sender.send(EMAIL))
                .isInstanceOf(TransientSendException.class)
                .hasMessageContaining(String.valueOf(status));
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 422})
    void refusalsAreNotRetried(int status) {
        server.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.valueOf(status)).body("{\"message\":\"domain is not verified\"}"));

        assertThatThrownBy(() -> sender.send(EMAIL))
                .isInstanceOf(PermanentSendException.class)
                .hasMessageContaining("domain is not verified");
    }

    @Test
    void networkErrorsAreRetried() {
        server.expect(requestTo("https://api.resend.com/emails")).andRespond(withException(new IOException("timed out")));

        assertThatThrownBy(() -> sender.send(EMAIL)).isInstanceOf(TransientSendException.class);
    }
}
