package com.progress.lunchledger.gmail;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailPublisher;
import com.progress.lunchledger.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Emails for payment tracking. As with friend requests, this only picks the template and values; the mail
 * service owns the wording. Inside a transaction they go out only if it commits.
 */
@Component
@RequiredArgsConstructor
public class GmailEmails {

    static final String DISCONNECTED = "gmail-disconnected";
    static final String REVIEW_NEEDED = "gmail-review-needed";

    private final EmailPublisher publisher;
    private final AppProperties props;

    /** Tells the owner that Google stopped accepting the grant, so nothing is being checked. */
    void disconnected(User owner, String gmailAddress) {
        publisher.publish(EmailMessage.create(DISCONNECTED, owner.getEmail(), Map.of(
                "recipientName", owner.getFullName(),
                "gmailAddress", gmailAddress == null || gmailAddress.isBlank() ? "your Gmail" : gmailAddress,
                "actionUrl", app() + "/settings/payments",
                "appUrl", app())));
    }

    /** At most one per sync: some alerts couldn't be recorded on their own. */
    void reviewNeeded(User owner, int count) {
        publisher.publish(EmailMessage.create(REVIEW_NEEDED, owner.getEmail(), Map.of(
                "recipientName", owner.getFullName(),
                "count", String.valueOf(count),
                "actionUrl", app() + "/settings/payments",
                "appUrl", app())));
    }

    private String app() {
        return props.frontendUrl().replaceAll("/+$", "");
    }
}
