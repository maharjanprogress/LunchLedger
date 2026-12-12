package com.progress.lunchledger.activity;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.HandoverChanged;
import com.progress.lunchledger.activity.ActivityEvents.LunchSaved;
import com.progress.lunchledger.activity.ActivityEvents.PaymentChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.lunch.LunchRepository;
import com.progress.lunchledger.lunch.LunchShare;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailPublisher;
import com.progress.lunchledger.payment.PaymentMethod;
import com.progress.lunchledger.restaurant.Restaurant;
import com.progress.lunchledger.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Who gets which activity email. Progress keeps the tabs; Kapil and Babita are linked friends, Sita is
 * linked but turned these emails off, Ram isn't linked to an account.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ActivityEmailsTest {

    @Mock
    private LunchRepository lunches;
    @Mock
    private ColleagueRepository colleagues;
    @Mock
    private LedgerService ledger;
    @Mock
    private EmailPublisher publisher;

    private ActivityEmails emails;

    private final User owner = user(1, "Progress Maharjan", true);
    private final Colleague me = colleague(10, "Me", null);
    private final Colleague kapil = colleague(21, "Kapil", user(2, "Kapil Shrestha", true));
    private final Colleague babita = colleague(22, "Babita", user(3, "Babita Rai", true));
    private final Colleague ram = colleague(23, "Ram", null);
    private final Colleague sita = colleague(24, "Sita", user(4, "Sita Gurung", false));
    private final Map<Long, BigDecimal> balances = new HashMap<>();

    private static User user(long id, String name, boolean wantsEmails) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        u.setEmail("user" + id + "@example.com");
        u.setActivityEmails(wantsEmails);
        return u;
    }

    private Colleague colleague(long id, String name, User linked) {
        Colleague c = new Colleague();
        c.setId(id);
        c.setName(name);
        c.setSelf(id == 10);
        c.setOwner(owner);
        c.setLinkedUser(linked);
        return c;
    }

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    @BeforeEach
    void setUp() {
        emails = new ActivityEmails(lunches, colleagues, ledger, publisher, new AppProperties("Asia/Kathmandu",
                "https://lunch.example.com/", null, null, null, null, null, null, null, null));
        List<Colleague> all = List.of(me, kapil, babita, ram, sita);
        when(colleagues.findAllById(any())).thenAnswer(inv -> {
            List<Colleague> out = new ArrayList<>();
            for (Object id : (Iterable<?>) inv.getArgument(0)) {
                all.stream().filter(c -> c.getId().equals(id)).findFirst().ifPresent(out::add);
            }
            return out;
        });
        when(ledger.totalsFor(anyCollection())).thenAnswer(inv -> {
            Map<Long, Totals> out = new HashMap<>();
            for (Colleague c : (Collection<Colleague>) inv.getArgument(0)) {
                out.put(c.getId(), totals(balances.getOrDefault(c.getId(), rs("0"))));
            }
            return out;
        });
        when(ledger.totalsFor(any(Colleague.class))).thenAnswer(inv ->
                totals(balances.getOrDefault(((Colleague) inv.getArgument(0)).getId(), rs("0"))));
    }

    private static Totals totals(BigDecimal balance) {
        return new Totals(rs("0"), rs("0"), rs("0"), rs("0"), balance, 0, null);
    }

    /** Thali for me (300), momo for Kapil (200), Ram 100, Sita 50; Babita takes 90 of Kapil's. */
    private Lunch lunch() {
        Restaurant cafe = new Restaurant();
        cafe.setName("Himalayan Java");
        Lunch l = new Lunch();
        l.setId(7L);
        l.setOwner(owner);
        l.setRestaurant(cafe);
        l.setLunchDate(LocalDate.of(2026, 12, 6));
        for (Object[] s : new Object[][]{{me, "300"}, {kapil, "200"}, {ram, "100"}, {sita, "50"}}) {
            LunchShare share = new LunchShare();
            share.setLunch(l);
            share.setColleague((Colleague) s[0]);
            share.setAmount(rs((String) s[1]));
            l.getShares().add(share);
        }
        Handover h = new Handover();
        h.setLunch(l);
        h.setFromColleague(kapil);
        HandoverPart p = new HandoverPart();
        p.setHandover(h);
        p.setColleague(babita);
        p.setAmount(rs("90"));
        h.getParts().add(p);
        l.getHandovers().add(h);
        when(lunches.findById(7L)).thenReturn(Optional.of(l));
        return l;
    }

    private List<EmailMessage> sent() {
        ArgumentCaptor<EmailMessage> c = ArgumentCaptor.forClass(EmailMessage.class);
        verify(publisher, atLeast(0)).publish(c.capture());
        return c.getAllValues();
    }

    private EmailMessage to(String email) {
        return sent().stream().filter(m -> m.to().equals(email)).findFirst().orElseThrow();
    }

    @Test
    void aNewLunchEmailsOnlyLinkedPeopleWhoWantIt() {
        lunch();
        balances.put(21L, rs("410"));
        balances.put(22L, rs("-10"));

        emails.lunchSaved(new LunchSaved(7L, true, Map.of()));

        assertThat(sent()).extracting(EmailMessage::to).containsExactly("user2@example.com", "user3@example.com");
        assertThat(sent()).extracting(EmailMessage::template).containsOnly(ActivityEmails.LUNCH);

        Map<String, String> k = to("user2@example.com").data();
        assertThat(k).containsEntry("recipientName", "Kapil Shrestha")
                .containsEntry("actorName", "Progress Maharjan")
                .containsEntry("change", "recorded")
                .containsEntry("restaurant", "Himalayan Java")
                .containsEntry("lunchDate", "Sun, 6 Dec 2026")
                .containsEntry("amount", "Rs. 110.00")
                .containsEntry("foodAmount", "Rs. 200.00")
                .containsEntry("coveredBy", "Babita Rs. 90.00")
                .containsEntry("balance", "Rs. 410.00")
                .containsEntry("balanceKind", "owe")
                .containsEntry("actionUrl", "https://lunch.example.com/tabs/21")
                .containsEntry("appUrl", "https://lunch.example.com");

        Map<String, String> b = to("user3@example.com").data();
        assertThat(b).containsEntry("amount", "Rs. 90.00")
                .containsEntry("tookOverFrom", "Kapil Rs. 90.00")
                .containsEntry("balance", "Rs. 10.00")
                .containsEntry("balanceKind", "credit")
                .doesNotContainKey("foodAmount");
    }

    @Test
    void anEditEmailsOnlyThoseWhosePartChanged() {
        lunch();
        // Before: Kapil 110 (unchanged), Babita wasn't on it (added). Sita's changed but she opted out.
        emails.lunchSaved(new LunchSaved(7L, false, Map.of(10L, rs("300"), 21L, rs("110.00"), 23L, rs("100"), 24L, rs("70"))));

        assertThat(sent()).extracting(EmailMessage::to).containsExactly("user3@example.com");
        assertThat(to("user3@example.com").data()).containsEntry("change", "added");
    }

    @Test
    void someoneTakenOffALunchHearsAboutIt() {
        lunch();
        emails.lunchSaved(new LunchSaved(7L, false, Map.of(10L, rs("300"), 21L, rs("110"), 22L, rs("90"),
                23L, rs("100"), 24L, rs("50"), 25L, rs("40"))));
        assertThat(sent()).isEmpty();

        Lunch l = lunch();
        l.getHandovers().clear();
        emails.lunchSaved(new LunchSaved(7L, false, Map.of(10L, rs("300"), 21L, rs("110"), 22L, rs("90"))));

        assertThat(to("user3@example.com").data()).containsEntry("change", "removed")
                .containsEntry("amount", "Rs. 0.00").containsEntry("previousAmount", "Rs. 90.00");
        assertThat(to("user2@example.com").data()).containsEntry("change", "updated")
                .containsEntry("amount", "Rs. 200.00").containsEntry("previousAmount", "Rs. 110.00")
                .doesNotContainKey("coveredBy");
    }

    @Test
    void aLunchDeletedMeanwhileSendsNothing() {
        when(lunches.findById(7L)).thenReturn(Optional.empty());
        emails.lunchSaved(new LunchSaved(7L, true, Map.of()));
        verify(publisher, never()).publish(any());
    }

    @Test
    void paymentsEmailThePayer() {
        balances.put(21L, rs("0"));
        emails.paymentChanged(new PaymentChanged(Change.UPDATED, 21L, rs("500"), rs("450"), LocalDate.of(2026, 12, 5),
                PaymentMethod.BANK_TRANSFER));

        EmailMessage m = to("user2@example.com");
        assertThat(m.template()).isEqualTo(ActivityEmails.PAYMENT);
        assertThat(m.data()).containsEntry("change", "updated").containsEntry("amount", "Rs. 500.00")
                .containsEntry("previousAmount", "Rs. 450.00").containsEntry("method", "bank transfer")
                .containsEntry("paidOn", "Sat, 5 Dec 2026").containsEntry("balanceKind", "settled");
    }

    @Test
    void paymentsFromUnlinkedColleaguesSendNothing() {
        emails.paymentChanged(new PaymentChanged(Change.CREATED, 23L, rs("100"), null, LocalDate.of(2026, 12, 5), PaymentMethod.CASH));
        verify(publisher, never()).publish(any());
    }

    @Test
    void aNewHandoverEmailsTheGiverAndEachTaker() {
        emails.handoverChanged(new HandoverChanged(Change.CREATED, 21L, LocalDate.of(2026, 12, 6), Map.of(),
                Map.of(22L, rs("50"), 10L, rs("40"))));

        assertThat(sent()).extracting(EmailMessage::to).containsExactly("user2@example.com", "user3@example.com");
        assertThat(to("user2@example.com").data()).containsEntry("role", "giver").containsEntry("change", "created")
                .containsEntry("amount", "Rs. 90.00")
                .containsEntry("takers", "Progress Maharjan Rs. 40.00, Babita Rs. 50.00");
        assertThat(to("user3@example.com").data()).containsEntry("role", "taker").containsEntry("change", "created")
                .containsEntry("giverName", "Kapil").containsEntry("amount", "Rs. 50.00");
    }

    @Test
    void anEditedHandoverSkipsTakersWhosePartStayedTheSame() {
        emails.handoverChanged(new HandoverChanged(Change.UPDATED, 23L, LocalDate.of(2026, 12, 6),
                Map.of(21L, rs("50"), 22L, rs("40")), Map.of(21L, rs("50"), 22L, rs("60"))));

        // Ram (the giver) isn't linked; Kapil's part didn't change.
        assertThat(sent()).extracting(EmailMessage::to).containsExactly("user3@example.com");
        assertThat(to("user3@example.com").data()).containsEntry("change", "updated")
                .containsEntry("amount", "Rs. 60.00").containsEntry("previousAmount", "Rs. 40.00");
    }

    @Test
    void aHandoverEditThatChangesNoAmountSendsNothing() {
        emails.handoverChanged(new HandoverChanged(Change.UPDATED, 21L, LocalDate.of(2026, 12, 6),
                Map.of(22L, rs("50")), Map.of(22L, rs("50.00"))));
        verify(publisher, never()).publish(any());
    }
}
