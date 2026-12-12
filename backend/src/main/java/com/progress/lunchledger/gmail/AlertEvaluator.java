package com.progress.lunchledger.gmail;

import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.gmail.parse.AlertParser.Direction;
import com.progress.lunchledger.gmail.parse.AlertParser.ParsedAlert;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Decides what to do with an alert from a monitored sender. Money is credited only when every check
 * passes; anything doubtful goes to the owner's review list instead, and alerts that aren't LunchLedger
 * payments at all are ignored. Pure logic, no I/O: the caller resolves usernames.
 */
public final class AlertEvaluator {

    private AlertEvaluator() {
    }

    /** A username that belongs to an accepted friend linked to one of the owner's colleague entries. */
    public record Match(Long colleagueId, String colleagueName, Long userId, String username) {
    }

    /**
     * @param amount      the single amount found (even for review, to prefill the form), else null
     * @param username    the username the decision is about, if any
     * @param colleagueId the resolved colleague, if exactly one
     */
    public record Decision(MessageOutcome outcome, ReviewReason reason, String detail, BigDecimal amount,
                           String username, Long colleagueId, String colleagueName, Long payerUserId) {

        static Decision ignored(ReviewReason reason) {
            return new Decision(MessageOutcome.IGNORED, reason, null, null, null, null, null, null);
        }
    }

    /**
     * @param senderAddress   the verified From address (already matched to a configured sender)
     * @param includesRemarks whether this sender's alerts show the payer's remarks
     * @param authenticated   Gmail confirmed the email really comes from the sender's domain
     * @param resolver        username → linked colleague of the owner, if any
     */
    public static Decision evaluate(ParsedAlert alert, String senderAddress, boolean includesRemarks, boolean authenticated,
                                    BigDecimal maxAutoAmount, Function<String, Optional<Match>> resolver) {
        BigDecimal amount = alert.amounts().size() == 1 ? alert.amounts().iterator().next() : null;

        Map<Long, Match> matches = new LinkedHashMap<>();
        for (String name : alert.usernames()) {
            resolver.apply(name).ifPresent(m -> matches.putIfAbsent(m.colleagueId(), m));
        }
        Match match = matches.size() == 1 ? matches.values().iterator().next() : null;
        String username = match != null ? match.username()
                : alert.usernames().isEmpty() ? null : alert.usernames().iterator().next();

        if (!alert.keywordFound()) {
            if (includesRemarks) {
                return Decision.ignored(ReviewReason.NO_KEYWORD);
            }
            // This sender never shows remarks, so a credit can't name the payer: let the owner pick.
            if (alert.direction() != Direction.CREDIT) {
                return Decision.ignored(ReviewReason.NOT_A_CREDIT);
            }
            if (!authenticated) {
                return review(ReviewReason.UNVERIFIED_SENDER, unverified(senderAddress), amount, null, null);
            }
            return review(ReviewReason.NO_REMARKS, amount == null
                    ? "Money came in, but its amount couldn't be read. Pick who paid."
                    : "Money came in, but this sender's alerts don't show remarks. Pick who paid.", amount, null, null);
        }

        if (!authenticated) {
            return review(ReviewReason.UNVERIFIED_SENDER, unverified(senderAddress), amount, username, match);
        }
        if (alert.direction() == Direction.DEBIT) {
            return review(ReviewReason.NOT_A_CREDIT, "This looks like money going out, not coming in.", amount, username, match);
        }
        if (alert.direction() != Direction.CREDIT) {
            return review(ReviewReason.UNCLEAR_DIRECTION, "Couldn't tell whether money came in or went out.", amount, username, match);
        }
        Set<String> currencies = alert.currencies();
        if (currencies.isEmpty()) {
            return review(ReviewReason.UNKNOWN_CURRENCY, "Couldn't confirm the amount is in NPR.", amount, username, match);
        }
        if (!currencies.equals(Set.of("NPR"))) {
            return review(ReviewReason.WRONG_CURRENCY, "The amount isn't in NPR (" + String.join(", ", currencies) + ").",
                    amount, username, match);
        }
        if (alert.amounts().isEmpty()) {
            return review(ReviewReason.NO_AMOUNT, "Couldn't find the amount.", null, username, match);
        }
        if (amount == null) {
            return review(ReviewReason.AMBIGUOUS_AMOUNT, "Found more than one amount, so it's unclear which was paid.",
                    null, username, match);
        }
        if (amount.signum() <= 0 || amount.scale() > 2 || amount.precision() - amount.scale() > 10) {
            return review(ReviewReason.INVALID_AMOUNT, "The amount " + amount.toPlainString() + " doesn't look right.",
                    null, username, match);
        }
        if (maxAutoAmount != null && amount.compareTo(maxAutoAmount) > 0) {
            return review(ReviewReason.OVER_LIMIT, "Amounts over Rs. " + maxAutoAmount.toPlainString()
                    + " are never recorded automatically.", amount, username, match);
        }
        if (alert.usernames().isEmpty()) {
            return review(ReviewReason.NO_USERNAME, "The keyword is there, but no username after it.", amount, null, null);
        }
        if (matches.size() > 1) {
            return review(ReviewReason.MULTIPLE_USERNAMES, "It names more than one of your linked colleagues.", amount, null, null);
        }
        if (match == null) {
            return review(ReviewReason.UNKNOWN_USERNAME, "\"" + username + "\" isn't a friend linked to any of your colleagues.",
                    amount, username, null);
        }
        return new Decision(MessageOutcome.CREDITED, null, null, Money.of(amount), match.username(),
                match.colleagueId(), match.colleagueName(), match.userId());
    }

    private static Decision review(ReviewReason reason, String detail, BigDecimal amount, String username, Match match) {
        return new Decision(MessageOutcome.REVIEW, reason, detail, amount, username,
                match == null ? null : match.colleagueId(), match == null ? null : match.colleagueName(),
                match == null ? null : match.userId());
    }

    private static String unverified(String sender) {
        return "Gmail couldn't confirm this email really came from " + sender + ".";
    }
}
