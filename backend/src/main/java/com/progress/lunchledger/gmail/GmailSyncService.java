package com.progress.lunchledger.gmail;

import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.gmail.GmailLeases.ManualClaim;
import com.progress.lunchledger.gmail.SyncContext.SenderRule;
import com.progress.lunchledger.gmail.api.FetchedMessage;
import com.progress.lunchledger.gmail.api.GmailApi;
import com.progress.lunchledger.gmail.api.GmailApiException;
import com.progress.lunchledger.gmail.api.GmailAuthException;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads new alerts from a user's Gmail and hands each to {@link GmailMessageProcessor}. Runs either from
 * the scheduler (connections that are due) or because someone pressed "Check now". Either way the run
 * holds the connection's lease, so a mailbox is never synced twice at once, even across instances.
 */
@Slf4j
@Service
public class GmailSyncService {

    static final Duration LEASE = Duration.ofMinutes(15);
    /** Also look this far behind the last sync: Gmail can index a message a little after it arrives. */
    static final Duration OVERLAP = Duration.ofHours(2);
    public static final Duration MANUAL_COOLDOWN = Duration.ofMinutes(2);
    static final int MAX_LISTED = 500;
    static final int MAX_FETCHED = 150;
    static final int DUE_BATCH = 10;

    private final GmailConnectionRepository connections;
    private final GmailMessageRepository messages;
    private final GmailMessageProcessor processor;
    private final GmailLeases leases;
    private final GmailApi api;
    private final TokenCipher cipher;
    private final GmailEmails emails;
    private final GmailFeature feature;
    private final UserRepository users;
    private final TransactionTemplate readTx;

    public GmailSyncService(GmailConnectionRepository connections, GmailMessageRepository messages,
                            GmailMessageProcessor processor, GmailLeases leases, GmailApi api, TokenCipher cipher,
                            GmailEmails emails, GmailFeature feature, UserRepository users, PlatformTransactionManager txm) {
        this.connections = connections;
        this.messages = messages;
        this.processor = processor;
        this.leases = leases;
        this.api = api;
        this.cipher = cipher;
        this.emails = emails;
        this.feature = feature;
        this.users = users;
        this.readTx = new TransactionTemplate(txm);
        this.readTx.setReadOnly(true);
    }

    /** What one run did. {@code credits} are payments recorded automatically. */
    public record RunResult(boolean completed, int credited, int review, List<Credit> credits, Set<Long> reviewColleagueIds) {
        static final RunResult NOT_RUN = new RunResult(false, 0, 0, List.of(), Set.of());
    }

    public record Credit(Long colleagueId, BigDecimal amount) {
    }

    /** Scheduler entry point: sync every connection that is due, a batch at a time. */
    public int runDue() {
        if (!feature.available()) {
            return 0;
        }
        int total = 0;
        List<Long> ids;
        do {
            ids = leases.claimDue(DUE_BATCH, LEASE);
            for (Long id : ids) {
                run(id);
            }
            total += ids.size();
        } while (ids.size() == DUE_BATCH);
        return total;
    }

    /**
     * "Check now", by the owner or by a payer from their tab. One shared cooldown per mailbox.
     *
     * @throws ApiException 429 during the cooldown, 409 while another sync is running
     */
    public RunResult runManual(long connectionId) {
        feature.require();
        ManualClaim claim = leases.claimManual(connectionId, LEASE, MANUAL_COOLDOWN);
        return switch (claim) {
            case CLAIMED -> run(connectionId);
            case COOLDOWN -> throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Gmail was checked moments ago. Try again in a couple of minutes.");
            case RUNNING -> throw ApiException.conflict("A check is already running. Try again in a minute.");
            case NOT_MONITORING -> throw ApiException.badRequest("Gmail payment checks aren't turned on.");
        };
    }

    /** Runs one sync of a connection whose lease this instance holds. Never throws. */
    RunResult run(long connectionId) {
        Snapshot snap;
        try {
            snap = readTx.execute(tx -> snapshot(connectionId).orElse(null));
        } catch (RuntimeException e) {
            log.error("Couldn't load Gmail connection {}", connectionId, e);
            leases.finishFailure(connectionId, "Couldn't load settings");
            return RunResult.NOT_RUN;
        }
        if (snap == null) {
            leases.release(connectionId);
            return RunResult.NOT_RUN;
        }

        Instant started = Instant.now();
        try {
            String refreshToken;
            try {
                refreshToken = cipher.decrypt(snap.tokenEnc(), snap.ctx().userId());
            } catch (IllegalStateException e) {
                throw new GmailAuthException("The stored Gmail access can't be read (was GMAIL_TOKEN_KEY changed?)");
            }
            String accessToken = api.accessToken(refreshToken);
            List<String> ids = new ArrayList<>(api.listMessageIds(accessToken, query(snap), MAX_LISTED));
            Collections.reverse(ids); // oldest first, so payments are recorded in the order they arrived
            Set<String> known = ids.isEmpty() ? Set.of() : messages.findKnownIds(snap.ctx().userId(), ids);
            List<String> todo = ids.stream().filter(id -> !known.contains(id)).toList();
            boolean complete = ids.size() < MAX_LISTED && todo.size() <= MAX_FETCHED;

            int credited = 0;
            int review = 0;
            List<Credit> credits = new ArrayList<>();
            Map<Long, Boolean> reviewColleagues = new LinkedHashMap<>();
            for (String id : todo.subList(0, Math.min(todo.size(), MAX_FETCHED))) {
                Optional<FetchedMessage> message = api.getMessage(accessToken, id);
                if (message.isEmpty()) {
                    continue; // deleted since it was listed
                }
                GmailMessageProcessor.Result r;
                try {
                    r = processor.process(snap.ctx(), message.get());
                } catch (DataIntegrityViolationException e) {
                    log.info("Gmail message {} was already processed elsewhere", id);
                    continue;
                } catch (SyncStoppedException e) {
                    leases.release(connectionId);
                    return RunResult.NOT_RUN;
                } catch (RuntimeException e) {
                    log.error("Failed to process Gmail message {} for user {}", id, snap.ctx().userId(), e);
                    complete = false; // keep the window so it's retried
                    continue;
                }
                if (r.outcome() == MessageOutcome.CREDITED) {
                    credited++;
                    credits.add(new Credit(r.colleagueId(), r.amount()));
                } else if (r.outcome() == MessageOutcome.REVIEW) {
                    review++;
                    if (r.colleagueId() != null) {
                        reviewColleagues.put(r.colleagueId(), true);
                    }
                }
            }

            leases.finishSuccess(connectionId, complete ? started : null, credited, review);
            if (review > 0) {
                emails.reviewNeeded(snap.owner(), review);
            }
            if (credited > 0 || review > 0) {
                log.info("Gmail sync for user {}: {} recorded, {} for review", snap.ctx().userId(), credited, review);
            }
            return new RunResult(complete, credited, review, credits, reviewColleagues.keySet());
        } catch (GmailAuthException e) {
            log.info("Gmail access for user {} stopped working: {}", snap.ctx().userId(), e.getMessage());
            if (leases.markNeedsReconnect(connectionId, snap.tokenEnc(), "Google stopped accepting LunchLedger's access to Gmail. Reconnect to keep checking.")) {
                emails.disconnected(snap.owner(), snap.gmailAddress());
            }
            return RunResult.NOT_RUN;
        } catch (GmailApiException | RestClientException e) {
            log.warn("Gmail sync for user {} failed: {}", snap.ctx().userId(), e.getMessage());
            leases.finishFailure(connectionId, "Couldn't reach Gmail. Will try again at the next check.");
            return RunResult.NOT_RUN;
        } catch (RuntimeException e) {
            log.error("Gmail sync for user {} failed", snap.ctx().userId(), e);
            leases.finishFailure(connectionId, "Something went wrong during the check. Will try again.");
            return RunResult.NOT_RUN;
        }
    }

    private record Snapshot(SyncContext ctx, String tokenEnc, String gmailAddress, Instant cursor, User owner) {
    }

    private Optional<Snapshot> snapshot(long connectionId) {
        return connections.findWithSenders(connectionId)
                .filter(GmailConnection::isMonitoring)
                .filter(c -> c.getRefreshTokenEnc() != null)
                .map(c -> {
                    Map<String, SenderRule> senders = c.getSenders().stream().collect(Collectors.toMap(
                            GmailSender::getAddress,
                            s -> new SenderRule(s.getAddress(), s.getMethod(), s.isIncludesRemarks()),
                            (a, b) -> a, LinkedHashMap::new));
                    User owner = users.findById(c.getUser().getId()).orElseThrow();
                    SyncContext ctx = new SyncContext(c.getId(), owner.getId(), c.getMonitoringSince(), senders,
                            List.copyOf(c.getKeywords()), feature.maxAutoAmount());
                    return new Snapshot(ctx, c.getRefreshTokenEnc(), c.getGmailAddress(), c.getSyncCursor(), owner);
                });
    }

    /** Gmail search: only the configured senders, only since the last sync (with overlap) and setup. */
    static String query(Set<String> senders, Instant monitoringSince, Instant cursor) {
        Instant from = monitoringSince;
        if (cursor != null && cursor.minus(OVERLAP).isAfter(from)) {
            from = cursor.minus(OVERLAP);
        }
        return "from:(" + String.join(" OR ", senders) + ") after:" + from.getEpochSecond();
    }

    private static String query(Snapshot s) {
        return query(s.ctx().senders().keySet(), s.ctx().monitoringSince(), s.cursor());
    }
}
