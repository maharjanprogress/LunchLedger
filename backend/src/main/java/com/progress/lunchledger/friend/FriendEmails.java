package com.progress.lunchledger.friend;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailPublisher;
import com.progress.lunchledger.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * The friend-request emails. This only picks the template and its values; the mail service owns the
 * wording and sends them. Call inside the transaction: the users' fields are read right away, and the
 * email goes out only if the transaction commits.
 */
@Component
@RequiredArgsConstructor
class FriendEmails {

    static final String REQUEST_RECEIVED = "friend-request-received";
    static final String REQUEST_ACCEPTED = "friend-request-accepted";

    private final EmailPublisher publisher;
    private final AppProperties props;

    /** Tells {@code addressee} that {@code requester} sent them a friend request. */
    void requestReceived(User requester, User addressee) {
        publisher.publish(EmailMessage.create(REQUEST_RECEIVED, addressee.getEmail(), data(addressee, requester)));
    }

    /** Tells {@code requester}, who sent the request, that {@code accepter} accepted it. */
    void requestAccepted(User requester, User accepter) {
        publisher.publish(EmailMessage.create(REQUEST_ACCEPTED, requester.getEmail(), data(requester, accepter)));
    }

    /** {@code recipient} gets the email; {@code actor} is the friend who sent or accepted. */
    private Map<String, String> data(User recipient, User actor) {
        String app = props.frontendUrl().replaceAll("/+$", "");
        return Map.of(
                "recipientName", recipient.getFullName(),
                "actorId", String.valueOf(actor.getId()),
                "actorName", actor.getFullName(),
                "actorUsername", actor.getUsername(),
                "actionUrl", app + "/friends",
                "appUrl", app);
    }
}
