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
            d -> d.get("actorName") + " accepted your friend request"),

    /** The code that finishes a sign-up. The code is in the subject so it shows in the notification. */
    EMAIL_VERIFICATION("email-verification", Fields.CODE,
            d -> d.get("code") + " is your LunchLedger verification code"),

    /** The code that lets the account's owner set a new password. */
    PASSWORD_RESET("password-reset", Fields.RESET,
            d -> d.get("code") + " is your LunchLedger password reset code"),

    /**
     * To a linked friend when the person who keeps their tab records or edits a lunch they're on, or that
     * moved part of someone's share to them. {@code change}: recorded, added, updated or removed.
     */
    LUNCH_ACTIVITY("lunch-activity", Fields.LUNCH, d -> switch (d.get("change")) {
        case "added" -> d.get("actorName") + " added you to lunch at " + d.get("restaurant") + ": your part is " + d.get("amount");
        case "updated" -> d.get("actorName") + " changed lunch at " + d.get("restaurant") + ": your part is now " + d.get("amount");
        case "removed" -> d.get("actorName") + " took you off lunch at " + d.get("restaurant");
        default -> d.get("actorName") + " recorded lunch at " + d.get("restaurant") + ": your part is " + d.get("amount");
    }),

    /** To a linked friend when a payment from them is recorded, changed or removed. */
    PAYMENT_ACTIVITY("payment-activity", Fields.PAYMENT, d -> switch (d.get("change")) {
        case "updated" -> d.get("actorName") + " changed your payment to " + d.get("amount");
        case "deleted" -> d.get("actorName") + " removed your payment of " + d.get("amount");
        default -> d.get("actorName") + " recorded your payment of " + d.get("amount");
    }),

    /**
     * To a linked friend when part of their tab is handed over ({@code role} giver), or when they take over
     * part of someone's ({@code role} taker). {@code change}: created, updated or deleted; a taker can also
     * be added or removed by an edit.
     */
    HANDOVER_ACTIVITY("handover-activity", Fields.HANDOVER, d -> {
        boolean giver = "giver".equals(d.get("role"));
        String change = d.get("change");
        if (giver) {
            return switch (change) {
                case "updated" -> d.get("actorName") + " changed who covers part of your tab";
                case "deleted" -> d.get("actorName") + " undid a handover of " + d.get("amount") + " of your tab";
                default -> d.get("actorName") + " handed over " + d.get("amount") + " of your tab";
            };
        }
        return switch (change) {
            case "updated" -> "Your part of " + d.get("giverName") + "'s tab is now " + d.get("amount");
            case "removed", "deleted" -> "You no longer cover " + d.get("amount") + " of " + d.get("giverName") + "'s tab";
            default -> "You took over " + d.get("amount") + " of " + d.get("giverName") + "'s tab";
        };
    }),

    /** To the owner: Google stopped accepting LunchLedger's Gmail access, so payments aren't being checked. */
    GMAIL_DISCONNECTED("gmail-disconnected", Fields.GMAIL_DISCONNECTED,
            d -> "Gmail payment checks have stopped"),

    /** To the owner: some payment alerts couldn't be recorded on their own. At most one per sync. */
    GMAIL_REVIEW_NEEDED("gmail-review-needed", Fields.GMAIL_REVIEW,
            d -> "1".equals(d.get("count")) ? "1 payment email needs your review"
                    : d.get("count") + " payment emails need your review");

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

        /** {@code expiresAt} (ISO-8601 instant): after it the code is useless, so the email is skipped. */
        static final List<String> CODE = List.of("recipientName", "code", "expiresInMinutes", "expiresAt", "appUrl");

        static final List<String> RESET = List.of(
                "recipientName", "username", "code", "expiresInMinutes", "expiresAt", "appUrl");

        /**
         * The actor keeps the recipient's tab. {@code balance} is what the recipient owes them now (or their
         * credit), {@code balanceKind} owe, credit or settled. {@code actionUrl} opens the tab.
         */
        private static final List<String> ACTIVITY = List.of("recipientName", "actorId", "actorName", "change",
                "amount", "balance", "balanceKind", "actionUrl", "settingsUrl", "appUrl");

        /** Optional: previousAmount, foodAmount, coveredBy + coveredAmount, tookOverFrom + tookOverAmount. */
        static final List<String> LUNCH = with(ACTIVITY, "restaurant", "lunchDate");

        /** Optional: previousAmount. */
        static final List<String> PAYMENT = with(ACTIVITY, "paidOn", "method");

        /** Optional: previousAmount; takers (giver) or giverName (taker). */
        static final List<String> HANDOVER = with(ACTIVITY, "role", "handedOn");

        private static List<String> with(List<String> base, String... more) {
            List<String> out = new java.util.ArrayList<>(base);
            out.addAll(List.of(more));
            return List.copyOf(out);
        }

        static final List<String> GMAIL_DISCONNECTED = List.of("recipientName", "gmailAddress", "actionUrl", "appUrl");
        static final List<String> GMAIL_REVIEW = List.of("recipientName", "count", "actionUrl", "appUrl");
    }
}
