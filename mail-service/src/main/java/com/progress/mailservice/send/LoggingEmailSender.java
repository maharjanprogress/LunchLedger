package com.progress.mailservice.send;

import lombok.extern.slf4j.Slf4j;

/** Used when no Resend API key is set (local development): prints the email instead of sending it. */
@Slf4j
public class LoggingEmailSender implements EmailSender {

    @Override
    public void send(OutgoingEmail email) {
        log.info("""
                Not sending (no RESEND_API_KEY). {} email {}
                From:    {}
                To:      {}
                Subject: {}

                {}""", email.template(), email.idempotencyKey(), email.from(), email.to(), email.subject(), email.text());
    }
}
