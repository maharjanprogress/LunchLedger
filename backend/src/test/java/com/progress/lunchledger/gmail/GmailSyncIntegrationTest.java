package com.progress.lunchledger.gmail;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.PaymentChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.gmail.GmailDtos.PayerCheckOutcome;
import com.progress.lunchledger.gmail.GmailDtos.PayerCheckResponse;
import com.progress.lunchledger.gmail.SyncContext.SenderRule;
import com.progress.lunchledger.gmail.api.FetchedMessage;
import com.progress.lunchledger.gmail.api.GmailApiException;
import com.progress.lunchledger.gmail.api.GmailAuthException;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.LunchDtos.LunchLineRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchRequest;
import com.progress.lunchledger.lunch.LunchService;
import com.progress.lunchledger.lunch.LunchShareRepository;
import com.progress.lunchledger.payment.Payment;
import com.progress.lunchledger.payment.PaymentDtos.PaymentRequest;
import com.progress.lunchledger.payment.PaymentMethod;
import com.progress.lunchledger.payment.PaymentRepository;
import com.progress.lunchledger.payment.PaymentSource;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantRequest;
import com.progress.lunchledger.restaurant.RestaurantService;
import com.progress.lunchledger.support.PostgresIntegrationTest;
import com.progress.lunchledger.tab.TabDtos.TabDetail;
import com.progress.lunchledger.tab.TabService;
import com.progress.lunchledger.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.progress.lunchledger.gmail.AlertSamples.fieldCredit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The whole sync path against Postgres: dedupe, review, leases, cooldowns and token failures. */
@RecordApplicationEvents
class GmailSyncIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private GmailSyncService sync;
    @Autowired
    private ApplicationEvents events;
    @Autowired
    private GmailMessageProcessor processor;
    @Autowired
    private GmailLeases leases;
    @Autowired
    private GmailSettingsService settings;
    @Autowired
    private GmailMessageRepository messages;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private LedgerService ledger;
    @Autowired
    private TabService tabs;
    @Autowired
    private RestaurantService restaurants;
    @Autowired
    private LunchService lunches;
    @Autowired
    private LunchShareRepository shares;
    @Autowired
    private com.progress.lunchledger.payment.PaymentService paymentService;

    private void inbox(String... ids) {
        when(gmailApi.accessToken(anyString())).thenReturn("access-token");
        when(gmailApi.listMessageIds(eq("access-token"), anyString(), anyInt())).thenReturn(List.of(ids));
    }

    private void message(FetchedMessage m) {
        when(gmailApi.getMessage("access-token", m.id())).thenReturn(Optional.of(m));
    }

    private List<Payment> paymentsOf(User owner) {
        return payments.findInRange(owner.getId(), LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1));
    }

    private Long lunchFor(User owner, Colleague who, String price) {
        Long restaurant = restaurants.create(owner.getId(), new RestaurantRequest("Momo Hut", null, null, null, null, null)).id();
        return lunches.create(owner.getId(), new LunchRequest(restaurant, LocalDate.now().minusDays(1), null,
                List.of(new LunchLineRequest(who.getId(), null, "Momo", new BigDecimal(price), 1)), null)).id();
    }

    @Test
    void creditsAVerifiedAlertOnceAndSettlesTheOldestLunchFirst() {
        User owner = user("owner");
        User payer = user("ram");
        Colleague ram = linkFriend(owner, payer);
        Long lunchId = lunchFor(owner, ram, "200.00");
        GmailConnection conn = monitoredGmail(owner, true);
        inbox("m-credit");
        message(alert("m-credit", Instant.now().minusSeconds(60), BANK, true,
                fieldCredit("RAM THAPA FT,lunch " + payer.getUsername().toUpperCase(), "120.00")));

        sync.runDue();

        List<Payment> list = paymentsOf(owner);
        assertThat(list).hasSize(1);
        Payment p = list.get(0);
        assertThat(p.getAmount()).isEqualByComparingTo("120.00");
        assertThat(p.getSource()).isEqualTo(PaymentSource.GMAIL);
        assertThat(p.getGmailMessageId()).isEqualTo("m-credit");
        assertThat(p.getMethod()).isEqualTo(PaymentMethod.BANK_TRANSFER);
        assertThat(p.getColleague().getId()).isEqualTo(ram.getId());
        assertThat(ledger.totalsFor(colleagues.findById(ram.getId()).orElseThrow()).balance()).isEqualByComparingTo("80.00");
        assertThat(shares.findByColleagueOldestFirst(ram.getId())).singleElement()
                .satisfies(s -> {
                    assertThat(s.getLunch().getId()).isEqualTo(lunchId);
                    assertThat(s.getStatus()).isEqualTo(ShareStatus.PARTIAL);
                });

        // The payer gets the same activity email as for a payment recorded by hand.
        assertThat(events.stream(PaymentChanged.class)).singleElement().satisfies(e -> {
            assertThat(e.change()).isEqualTo(Change.CREATED);
            assertThat(e.colleagueId()).isEqualTo(ram.getId());
            assertThat(e.amount()).isEqualByComparingTo("120.00");
        });

        GmailConnection after = connections.findById(conn.getId()).orElseThrow();
        assertThat(after.getLastSuccessAt()).isNotNull();
        assertThat(after.getLastRunCredited()).isEqualTo(1);
        assertThat(after.getNextSyncAt()).isAfter(Instant.now().plus(Duration.ofMinutes(14)));

        // The next run sees the same message again (overlap window): nothing new is recorded or fetched.
        makeDue(conn);
        sync.runDue();
        assertThat(paymentsOf(owner)).hasSize(1);
        assertThat(events.stream(PaymentChanged.class)).hasSize(1);
        verify(gmailApi, times(1)).getMessage("access-token", "m-credit");
    }

    @Test
    void twoInstancesProcessingTheSameMessageRecordOnePayment() throws Exception {
        User owner = user("owner");
        User payer = user("hari");
        Colleague hari = linkFriend(owner, payer);
        GmailConnection conn = monitoredGmail(owner, true);
        SyncContext ctx = new SyncContext(conn.getId(), owner.getId(), Instant.now().minus(Duration.ofHours(1)),
                Map.of(BANK, new SenderRule(BANK, PaymentMethod.WALLET, true)), List.of("lunch"), new BigDecimal("100000"));
        FetchedMessage m = alert("m-race", Instant.now(), BANK, true, fieldCredit("lunch " + payer.getUsername(), "75.00"));

        CountDownLatch start = new CountDownLatch(1);
        Callable<String> attempt = () -> {
            start.await();
            try {
                GmailMessageProcessor.Result r = processor.process(ctx, m);
                return r.outcome() == null ? "skipped" : r.outcome().name();
            } catch (DataIntegrityViolationException e) {
                return "duplicate";
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            results.add(pool.submit(attempt));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : results) {
            outcomes.add(f.get());
        }
        pool.shutdown();

        assertThat(Collections.frequency(outcomes, "CREDITED")).isEqualTo(1);
        assertThat(outcomes).allMatch(o -> o.equals("CREDITED") || o.equals("skipped") || o.equals("duplicate"));
        assertThat(paymentsOf(owner)).singleElement().satisfies(p -> {
            assertThat(p.getColleague().getId()).isEqualTo(hari.getId());
            assertThat(p.getMethod()).isEqualTo(PaymentMethod.WALLET);
        });
    }

    @Test
    void theDatabaseRefusesASecondPaymentForTheSameEmail() {
        User owner = user("owner");
        Colleague c = linkFriend(owner, user("gita"));
        PaymentRequest req = new PaymentRequest(c.getId(), new BigDecimal("10.00"), LocalDate.now(), PaymentMethod.BANK_TRANSFER, null);
        tx.executeWithoutResult(t -> paymentService.recordFromGmail(owner.getId(), req, "m-unique"));

        assertThatThrownBy(() -> tx.executeWithoutResult(t -> paymentService.recordFromGmail(owner.getId(), req, "m-unique")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(paymentsOf(owner)).hasSize(1);
    }

    @Test
    void doubtfulAlertsGoToReviewAndCanBeRecordedOnce() {
        User owner = user("owner");
        User payer = user("sita");
        Colleague sita = linkFriend(owner, payer);
        monitoredGmail(owner, true);
        inbox("m-unverified", "m-stranger");
        // No DMARC/DKIM pass: could be forged
        message(alert("m-unverified", Instant.now(), BANK, false, fieldCredit("lunch " + payer.getUsername(), "300.00")));
        // Verified, but the name isn't a linked friend
        message(alert("m-stranger", Instant.now(), BANK, true, fieldCredit("lunch nobody-here", "50.00")));

        sync.runDue();

        assertThat(paymentsOf(owner)).isEmpty();
        GmailDtos.Activity activity = settings.activity(owner.getId());
        assertThat(activity.review()).hasSize(2);
        GmailDtos.MessageView unverified = activity.review().stream()
                .filter(v -> v.reason() == ReviewReason.UNVERIFIED_SENDER).findFirst().orElseThrow();
        assertThat(unverified.amount()).isEqualByComparingTo("300.00");
        assertThat(unverified.colleagueId()).isEqualTo(sita.getId());
        assertThat(unverified.colleagueName()).isEqualTo(sita.getName());
        assertThat(unverified.gmailUrl()).contains("#all/m-unverified");
        assertThat(activity.review()).anyMatch(v -> v.reason() == ReviewReason.UNKNOWN_USERNAME && "nobody-here".equals(v.username()));
        assertThat(settings.reviewCount(owner.getId())).isEqualTo(2);

        PaymentRequest req = new PaymentRequest(sita.getId(), new BigDecimal("300.00"), LocalDate.now(), PaymentMethod.BANK_TRANSFER, null);
        settings.recordFromReview(owner.getId(), unverified.id(), req);

        assertThat(paymentsOf(owner)).singleElement().satisfies(p -> {
            assertThat(p.getGmailMessageId()).isEqualTo("m-unverified");
            assertThat(p.getSource()).isEqualTo(PaymentSource.GMAIL);
        });
        assertThat(messages.findById(unverified.id()).orElseThrow().getOutcome()).isEqualTo(MessageOutcome.RECORDED);
        assertThatThrownBy(() -> settings.recordFromReview(owner.getId(), unverified.id(), req))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.CONFLICT);
        assertThat(settings.reviewCount(owner.getId())).isEqualTo(1);

        // Someone else can't touch the owner's review items.
        User other = user("other");
        Long strangerItem = activity.review().stream().filter(v -> v.reason() == ReviewReason.UNKNOWN_USERNAME).findFirst().orElseThrow().id();
        assertThatThrownBy(() -> settings.dismiss(other.getId(), strangerItem))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
        settings.dismiss(owner.getId(), strangerItem);
        assertThat(settings.reviewCount(owner.getId())).isZero();
    }

    @Test
    void creditsFromASenderWithoutRemarksAlwaysNeedReview() {
        User owner = user("owner");
        linkFriend(owner, user("bina"));
        monitoredGmail(owner, false);
        inbox("m-noremarks");
        message(alert("m-noremarks", Instant.now(), BANK, true, AlertSamples.sentenceCredit("1,500.00")));

        sync.runDue();

        assertThat(paymentsOf(owner)).isEmpty();
        assertThat(settings.activity(owner.getId()).review()).singleElement().satisfies(v -> {
            assertThat(v.reason()).isEqualTo(ReviewReason.NO_REMARKS);
            assertThat(v.amount()).isEqualByComparingTo("1500.00");
        });
    }

    @Test
    void ignoresMailFromBeforeSetupAndFromOtherSenders() {
        User owner = user("owner");
        User payer = user("maya");
        linkFriend(owner, payer);
        monitoredGmail(owner, true);
        inbox("m-old", "m-other");
        message(alert("m-old", Instant.now().minus(Duration.ofDays(2)), BANK, true, fieldCredit("lunch " + payer.getUsername(), "40.00")));
        message(alert("m-other", Instant.now(), "promo@shop.example.np", true, fieldCredit("lunch " + payer.getUsername(), "40.00")));

        sync.runDue();

        assertThat(paymentsOf(owner)).isEmpty();
        assertThat(messages.findByOutcome(owner.getId(), List.of(MessageOutcome.IGNORED), org.springframework.data.domain.Pageable.unpaged()))
                .extracting(GmailMessage::getReason)
                .containsExactlyInAnyOrder(ReviewReason.BEFORE_SETUP, ReviewReason.NOT_MONITORED);
        assertThat(settings.reviewCount(owner.getId())).isZero();
    }

    @Test
    void revokedAccessNeedsReconnectAndKeepsTheSetupTime() {
        User owner = user("owner");
        GmailConnection conn = monitoredGmail(owner, true);
        when(gmailApi.accessToken(anyString())).thenThrow(new GmailAuthException("Google answered 400 (invalid_grant)"));

        sync.runDue();

        GmailConnection after = connections.findById(conn.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(GmailStatus.NEEDS_RECONNECT);
        assertThat(after.getRefreshTokenEnc()).isNull();
        assertThat(after.getNextSyncAt()).isNull();
        assertThat(after.getMonitoringSince()).isEqualTo(conn.getMonitoringSince());
        assertThat(after.getLastError()).contains("Reconnect");
        assertThat(leases.claimDue(10, Duration.ofMinutes(1))).doesNotContain(conn.getId());
    }

    @Test
    void temporaryGmailFailureKeepsCheckingLater() {
        User owner = user("owner");
        GmailConnection conn = monitoredGmail(owner, true);
        when(gmailApi.accessToken(anyString())).thenReturn("access-token");
        when(gmailApi.listMessageIds(anyString(), anyString(), anyInt())).thenThrow(new GmailApiException("Google answered 503"));

        sync.runDue();

        GmailConnection after = connections.findById(conn.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(GmailStatus.ACTIVE);
        assertThat(after.getFailureCount()).isEqualTo(1);
        assertThat(after.getLastError()).isNotBlank();
        assertThat(after.getLastSuccessAt()).isNull();
        assertThat(after.getNextSyncAt()).isAfter(Instant.now());
        assertThat(after.getRefreshTokenEnc()).isEqualTo(conn.getRefreshTokenEnc());
    }

    @Test
    void ownerAndPayerShareOneCheckNowCooldown() {
        User owner = user("owner");
        User payer = user("kiran");
        Colleague kiran = linkFriend(owner, payer);
        GmailConnection conn = monitoredGmail(owner, true);
        when(gmailApi.accessToken(anyString())).thenReturn("access-token");
        when(gmailApi.listMessageIds(eq("access-token"), anyString(), anyInt()))
                .thenReturn(List.of())
                .thenReturn(List.of("m-paid"));
        message(alert("m-paid", Instant.now(), BANK, true, fieldCredit("lunch " + payer.getUsername(), "90.00")));

        sync.runManual(conn.getId());

        // The payer presses "I've paid" right after the owner's check: refused, nothing runs.
        assertThatThrownBy(() -> tabs.checkPayment(payer.getId(), kiran.getId()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThatThrownBy(() -> sync.runManual(conn.getId()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        endCooldown(conn);
        PayerCheckResponse r = tabs.checkPayment(payer.getId(), kiran.getId());
        assertThat(r.outcome()).isEqualTo(PayerCheckOutcome.RECORDED);
        assertThat(r.amount()).isEqualByComparingTo("90.00");
        assertThat(paymentsOf(owner)).hasSize(1);

        // Only people with a tab may ask.
        User stranger = user("stranger");
        endCooldown(conn);
        assertThatThrownBy(() -> tabs.checkPayment(stranger.getId(), kiran.getId()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void aCheckIsRefusedWhileAnotherSyncHoldsTheLease() {
        User owner = user("owner");
        GmailConnection conn = monitoredGmail(owner, true);
        assertThat(leases.claimDue(10, Duration.ofMinutes(5))).contains(conn.getId());

        assertThatThrownBy(() -> sync.runManual(conn.getId()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void tabShowsTheRemarkHintOnlyWhenTheOwnerIsMonitoring() {
        User owner = user("owner");
        User payer = user("anil");
        Colleague anil = linkFriend(owner, payer);

        TabDetail before = tabs.get(payer.getId(), anil.getId());
        assertThat(before.payTo().remarkHint()).isNull();
        assertThat(before.payTo().canCheck()).isFalse();

        monitoredGmail(owner, true);
        TabDetail after = tabs.get(payer.getId(), anil.getId());
        assertThat(after.payTo().remarkHint()).isEqualTo("lunch " + payer.getUsername());
        assertThat(after.payTo().canCheck()).isTrue();
    }

    @Test
    void eachDueConnectionIsLeasedByExactlyOneInstance() throws Exception {
        List<Long> mine = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            mine.add(monitoredGmail(user("lease"), true).getId());
        }
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<List<Long>>> claims = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            claims.add(pool.submit(() -> {
                start.await();
                return leases.claimDue(2, Duration.ofMinutes(5));
            }));
        }
        start.countDown();
        List<Long> claimed = new ArrayList<>();
        for (Future<List<Long>> f : claims) {
            claimed.addAll(f.get());
        }
        pool.shutdown();

        assertThat(claimed).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(mine);
        assertThat(leases.claimDue(10, Duration.ofMinutes(5))).isEmpty();
    }
}
