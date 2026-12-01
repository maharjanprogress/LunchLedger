package com.progress.mailservice.template;

import com.progress.mailservice.InvalidMessageException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The emails this service knows. Each key has templates/email/&lt;key&gt;.html and .txt.
 * To add one: add a constant here, its two templates, and publish messages with its key from the backend.
 */
public enum EmailTemplate {

    /** To the person who received a friend request. */
    FRIEND_REQUEST_RECEIVED("friend-request-received", Fields.FRIEND,
            d -> d.get("actorName") + " sent you a friend request"),

    /** To the person who sent the request, once the other person accepts. */
    FRIEND_REQUEST_ACCEPTED("friend-request-accepted", Fields.FRIEND,
            d -> d.get("actorName") + " accepted your friend request");

    private final String key;
    private final List<String> requiredFields;
    private final Function<Map<String, String>, String> subject;

    EmailTemplate(String key, List<String> requiredFields, Function<Map<String, String>, String> subject) {
        this.key = key;
        this.requiredFields = requiredFields;
        this.subject = subject;
    }

    public String key() {
        return key;
    }

    public List<String> requiredFields() {
        return requiredFields;
    }

    public String subject(Map<String, String> data) {
        return subject.apply(data);
    }

    public static EmailTemplate fromKey(String key) {
        return Arrays.stream(values())
                .filter(t -> t.key.equals(key))
                .findFirst()
                .orElseThrow(() -> new InvalidMessageException("Unknown email template '" + key + "'"));
    }

    private static final class Fields {
        /** The recipient is the person the email goes to; the actor is the friend who sent or accepted. */
        static final List<String> FRIEND = List.of(
                "recipientName", "actorId", "actorName", "actorUsername", "actionUrl", "appUrl");
    }
}
