package com.progress.lunchledger.gmail;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.friend.FriendshipRepository;
import com.progress.lunchledger.gmail.AlertEvaluator.Decision;
import com.progress.lunchledger.gmail.AlertEvaluator.Match;
import com.progress.lunchledger.gmail.SyncContext.SenderRule;
import com.progress.lunchledger.gmail.api.FetchedMessage;
import com.progress.lunchledger.gmail.parse.AlertParser;
import com.progress.lunchledger.gmail.parse.AuthenticationResults;
import com.progress.lunchledger.gmail.parse.SenderAddress;
import com.progress.lunchledger.payment.Payment;
import com.progress.lunchledger.payment.PaymentDtos.PaymentRequest;
import com.progress.lunchledger.payment.PaymentService;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Handles one Gmail message in its own transaction: decide, record that the message was seen, and (when
 * every check passes) record the payment and reallocate the colleague's balance. All of it commits
 * together or not at all. The unique keys on gmail_messages and payments stop a second instance or a
 * retry from recording the same message twice; the caller treats that violation as "already done".
 */
@Slf4j
@Component
@RequiredArgsConstructor
class GmailMessageProcessor {

    private final GmailMessageRepository messages;
    private final GmailConnectionRepository connections;
    private final ColleagueRepository colleagues;
    private final FriendshipRepository friendships;
    private final UserRepository users;
    private final PaymentService paymentService;
    private final Clock clock;

    /** @param outcome null if the message had already been processed */
    record Result(MessageOutcome outcome, Long colleagueId, BigDecimal amount) {
        static final Result SKIPPED = new Result(null, null, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Result process(SyncContext ctx, FetchedMessage m) {
        if (messages.isKnown(ctx.userId(), m.id())) {
            return Result.SKIPPED;
        }
        if (connections.findStatus(ctx.connectionId()).orElse(null) != GmailStatus.ACTIVE) {
            throw new SyncStoppedException();
        }

        GmailMessage row = new GmailMessage();
        row.setUserId(ctx.userId());
        row.setGmailMessageId(m.id());
        row.setReceivedAt(m.receivedAt());

        Optional<String> from = SenderAddress.parse(m.header("From"));
        SenderRule rule = from.map(ctx.senders()::get).orElse(null);
        row.setSender(truncate(from.orElse(null), 255));
        if (rule == null) {
            return save(row, Decision.ignored(ReviewReason.NOT_MONITORED));
        }
        if (m.receivedAt().isBefore(ctx.monitoringSince())) {
            return save(row, Decision.ignored(ReviewReason.BEFORE_SETUP));
        }

        Decision decision;
        try {
            boolean authenticated = AuthenticationResults.verifies(m.headers(), SenderAddress.domain(rule.address()));
            decision = AlertEvaluator.evaluate(AlertParser.parse(m.text(), ctx.keywords()), rule.address(),
                    rule.includesRemarks(), authenticated, ctx.maxAutoAmount(), name -> resolve(ctx.userId(), name));
        } catch (RuntimeException e) {
            log.warn("Couldn't read Gmail message {} for user {}: {}", m.id(), ctx.userId(), e.toString());
            decision = new Decision(MessageOutcome.REVIEW, ReviewReason.UNREADABLE, "Couldn't read this email.",
                    null, null, null, null, null);
        }

        if (decision.outcome() != MessageOutcome.IGNORED) {
            row.setSubject(truncate(m.header("Subject"), 255));
            row.setMethod(rule.method());
        }
        Result result = save(row, decision);
        if (decision.outcome() == MessageOutcome.CREDITED) {
            return credit(ctx, m, rule, row, decision);
        }
        return result;
    }

    private Result credit(SyncContext ctx, FetchedMessage m, SenderRule rule, GmailMessage row, Decision d) {
        LocalDate today = LocalDate.now(clock);
        LocalDate paidOn = LocalDate.ofInstant(m.receivedAt(), clock.getZone());
        if (paidOn.isAfter(today)) {
            paidOn = today;
        }
        PaymentRequest req = new PaymentRequest(d.colleagueId(), d.amount(), paidOn, rule.method(),
                "Recorded automatically from a " + rule.address() + " alert");
        // Joins this transaction: if it fails (say the colleague was unlinked a moment ago), nothing about this
        // message is kept and the next sync looks at it again.
        Payment p = paymentService.recordFromGmail(ctx.userId(), req, m.id());
        row.setPaymentId(p.getId());

        Colleague colleague = p.getColleague();
        log.info("Recorded {} from Gmail message {} for user {} (colleague {})", p.getAmount(), m.id(), ctx.userId(), colleague.getId());
        return new Result(MessageOutcome.CREDITED, colleague.getId(), p.getAmount());
    }

    private Result save(GmailMessage row, Decision d) {
        row.setOutcome(d.outcome());
        row.setReason(d.reason());
        row.setDetail(truncate(d.detail(), 300));
        if (d.outcome() != MessageOutcome.IGNORED) {
            row.setAmount(d.amount() != null && d.amount().scale() <= 2 && d.amount().precision() - d.amount().scale() <= 10
                    ? d.amount() : null);
            row.setUsername(truncate(d.username(), 40));
            row.setColleagueId(d.colleagueId());
        }
        messages.saveAndFlush(row);
        return new Result(d.outcome(), d.colleagueId(), row.getAmount());
    }

    /** A username counts only if it's an accepted friend linked to one of the owner's colleague entries. */
    private Optional<Match> resolve(Long ownerId, String username) {
        return users.findByUsernameIgnoreCase(username)
                .filter(u -> !u.getId().equals(ownerId))
                .filter(u -> friendships.areFriends(ownerId, u.getId()))
                .flatMap(u -> colleagues.findByOwnerAndLinkedUser(ownerId, u.getId())
                        .filter(c -> !c.isSelf())
                        .map(c -> new Match(c.getId(), c.getName(), u.getId(), u.getUsername())));
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.replaceAll("\\p{Cntrl}+", " ").trim();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
