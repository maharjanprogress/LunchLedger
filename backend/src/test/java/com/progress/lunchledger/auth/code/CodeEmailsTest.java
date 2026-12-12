package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailNotSentException;
import com.progress.lunchledger.notification.EmailPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CodeEmailsTest {

    private static final Instant EXPIRES = Instant.parse("2026-12-04T06:10:00Z");

    private final EmailPublisher publisher = mock(EmailPublisher.class);
    private final CodeEmails emails = new CodeEmails(publisher, new AppProperties("Asia/Kathmandu",
            "https://lunch.progress.com.np/", null, null, null, null, new AppProperties.Mail(true, "email.send"),
            new AppProperties.EmailCodes(Duration.ofMinutes(10), 5, Duration.ofSeconds(60), 5), null, null));

    private EmailMessage published() {
        ArgumentCaptor<EmailMessage> msg = ArgumentCaptor.forClass(EmailMessage.class);
        verify(publisher).publishNow(msg.capture());
        return msg.getValue();
    }

    @Test
    void verificationEmail() {
        when(publisher.publishNow(any())).thenReturn(true);

        emails.sendVerification("asha@gmail.com", "Asha Shrestha", "482913", EXPIRES);

        EmailMessage m = published();
        assertThat(m.template()).isEqualTo("email-verification");
        assertThat(m.to()).isEqualTo("asha@gmail.com");
        assertThat(m.data()).isEqualTo(Map.of(
                "recipientName", "Asha Shrestha",
                "code", "482913",
                "expiresInMinutes", "10",
                "expiresAt", "2026-12-04T06:10:00Z",
                "appUrl", "https://lunch.progress.com.np"));
    }

    @Test
    void passwordResetEmailRemindsTheUsername() {
        when(publisher.publishNow(any())).thenReturn(true);

        emails.sendPasswordReset("asha@gmail.com", "Asha Shrestha", "asha", "482913", EXPIRES);

        EmailMessage m = published();
        assertThat(m.template()).isEqualTo("password-reset");
        assertThat(m.data()).containsEntry("username", "asha").containsEntry("code", "482913");
    }

    @Test
    void aFailedSendTellsTheUserToTryAgain() {
        when(publisher.publishNow(any())).thenThrow(new EmailNotSentException("Kafka is down", null));

        assertThatThrownBy(() -> emails.sendVerification("asha@gmail.com", "Asha", "482913", EXPIRES))
                .isInstanceOf(ApiException.class)
                .satisfies(t -> assertThat(((ApiException) t).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE))
                .hasMessageContaining("couldn't send the email");
    }

    @Test
    void withMailTurnedOffTheCodeIsOnlyLogged() {
        when(publisher.publishNow(any())).thenReturn(false);

        assertThatCode(() -> emails.sendVerification("asha@gmail.com", "Asha", "482913", EXPIRES))
                .doesNotThrowAnyException();
    }
}
