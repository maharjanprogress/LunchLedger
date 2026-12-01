package com.progress.mailservice.config;

import com.progress.mailservice.send.EmailSender;
import com.progress.mailservice.send.LoggingEmailSender;
import com.progress.mailservice.send.ResendEmailSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Slf4j
@Configuration
public class SenderConfig {

    @Bean
    EmailSender emailSender(MailProperties props, RestClient.Builder builder) {
        MailProperties.Resend resend = props.resend();
        if (!resend.isConfigured()) {
            log.warn("RESEND_API_KEY is not set: emails are written to this log instead of being sent.");
            return new LoggingEmailSender();
        }
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(resend.connectTimeout()).build());
        factory.setReadTimeout(resend.readTimeout());
        log.info("Sending email through Resend as {}", props.from());
        return new ResendEmailSender(builder.requestFactory(factory), resend);
    }
}
