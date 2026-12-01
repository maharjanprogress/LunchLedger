package com.progress.mailservice.send;

import com.progress.mailservice.Recipients;
import com.progress.mailservice.config.MailProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

/** Sends through the Resend HTTP API (POST /emails). */
@Slf4j
public class ResendEmailSender implements EmailSender {

    private final RestClient client;

    /** The builder should already carry the request factory (timeouts); see SenderConfig. */
    public ResendEmailSender(RestClient.Builder builder, MailProperties.Resend resend) {
        this.client = builder
                .baseUrl(resend.baseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + resend.apiKey())
                .defaultHeader(HttpHeaders.USER_AGENT, "lunchledger-mail-service")
                .build();
    }

    @Override
    public void send(OutgoingEmail email) {
        var body = new SendRequest(email.from(), List.of(email.to()), email.subject(), email.html(), email.text(),
                List.of(new Tag("template", email.template())));
        try {
            SendResponse res = client.post()
                    .uri("/emails")
                    // Resend drops a repeat with the same key (for 24h), so a redelivered message isn't sent twice.
                    .header("Idempotency-Key", email.idempotencyKey())
                    .body(body)
                    .retrieve()
                    .body(SendResponse.class);
            log.info("Sent {} email {} to {} (Resend id {})", email.template(), email.idempotencyKey(),
                    Recipients.mask(email.to()), res == null ? "?" : res.id());
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String detail = "Resend answered " + status + ": " + e.getResponseBodyAsString();
            // 429: rate limited. 409: the same idempotency key is still being processed. 5xx: their side.
            if (status == 429 || status == 409 || status >= 500) {
                throw new TransientSendException(detail, e);
            }
            throw new PermanentSendException(detail, e);
        } catch (ResourceAccessException e) {
            throw new TransientSendException("Could not reach Resend: " + e.getMessage(), e);
        }
    }

    record SendRequest(String from, List<String> to, String subject, String html, String text, List<Tag> tags) {
    }

    record Tag(String name, String value) {
    }

    record SendResponse(String id) {
    }
}
