package com.progress.lunchledger.ledger;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.handover.HandoverRepository;
import com.progress.lunchledger.ledger.LedgerDtos.EntryType;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerEntry;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.lunch.LunchItemRepository;
import com.progress.lunchledger.lunch.LunchShare;
import com.progress.lunchledger.lunch.LunchShareRepository;
import com.progress.lunchledger.payment.PaymentRepository;
import com.progress.lunchledger.restaurant.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/** Hari (a guest) ate 60 + 30; his 90 is handed over to Ram (50) and Shyam (40). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LedgerServiceHandoverTest {

    @Mock
    private LunchShareRepository shares;
    @Mock
    private LunchItemRepository items;
    @Mock
    private PaymentRepository payments;
    @Mock
    private ColleagueRepository colleagues;
    @Mock
    private HandoverRepository handovers;
    @Mock
    private HandoverPartRepository handoverParts;
    @InjectMocks
    private LedgerService ledger;

    private final Colleague hari = colleague(11, "Hari");
    private final Colleague ram = colleague(12, "Ram");
    private final Colleague shyam = colleague(13, "Shyam");
    private final Restaurant bajeko = new Restaurant();

    private LunchShare hari1, hari2, ramLunch;
    private Handover handover;

    private static Colleague colleague(long id, String name) {
        Colleague c = new Colleague();
        c.setId(id);
        c.setName(name);
        return c;
    }

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    private LunchShare share(long lunchId, LocalDate date, Colleague c, String amount) {
        Lunch l = new Lunch();
        l.setId(lunchId);
        l.setLunchDate(date);
        l.setRestaurant(bajeko);
        LunchShare s = new LunchShare();
        s.setLunch(l);
        s.setColleague(c);
        s.setAmount(rs(amount));
        s.setPaidAmount(rs("0"));
        s.setStatus(ShareStatus.PENDING);
        return s;
    }

    private HandoverPart part(Colleague c, String amount) {
        HandoverPart p = new HandoverPart();
        p.setHandover(handover);
        p.setColleague(c);
        p.setAmount(rs(amount));
        p.setPaidAmount(rs("0"));
        p.setStatus(ShareStatus.PENDING);
        handover.getParts().add(p);
        return p;
    }

    @BeforeEach
    void setUp() {
        bajeko.setName("Bajeko Sekuwa");
        hari1 = share(1, LocalDate.of(2026, 12, 1), hari, "60");
        hari2 = share(2, LocalDate.of(2026, 12, 2), hari, "30");
        ramLunch = share(3, LocalDate.of(2026, 12, 3), ram, "400");

        handover = new Handover();
        handover.setId(7L);
        handover.setFromColleague(hari);
        handover.setHandedOn(LocalDate.of(2026, 12, 6));
        HandoverPart ramPart = part(ram, "50");
        HandoverPart shyamPart = part(shyam, "40");

        when(shares.findByColleagueOldestFirst(11L)).thenReturn(List.of(hari1, hari2));
        when(shares.findByColleagueOldestFirst(12L)).thenReturn(List.of(ramLunch));
        when(shares.findByColleagueOldestFirst(13L)).thenReturn(List.of());
        when(handoverParts.findTakenBy(11L)).thenReturn(List.of());
        when(handoverParts.findTakenBy(12L)).thenReturn(List.of(ramPart));
        when(handoverParts.findTakenBy(13L)).thenReturn(List.of(shyamPart));
        when(handovers.sumGivenBy(anyLong())).thenReturn(rs("0"));
        when(handovers.sumGivenBy(11L)).thenReturn(rs("90"));
        when(handovers.findGivenBy(anyLong())).thenReturn(List.of());
        when(handovers.findGivenBy(11L)).thenReturn(List.of(handover));
        when(handovers.findWithParts(anyCollection())).thenReturn(List.of(handover));
        when(payments.sumByColleague(anyLong())).thenReturn(rs("0"));
        when(payments.sumByColleague(12L)).thenReturn(rs("420"));
        when(payments.findByColleague(anyLong())).thenReturn(List.of());
        when(items.findByColleague(anyLong())).thenReturn(List.of());
        when(colleagues.findAllById(any())).thenAnswer(inv -> {
            List<Colleague> out = new ArrayList<>();
            for (Object id : (Iterable<?>) inv.getArgument(0)) {
                out.add(List.of(hari, ram, shyam).stream().filter(c -> c.getId().equals(id)).findFirst().orElseThrow());
            }
            return out;
        });
    }

    @Test
    void handoverSettlesTheGuestsLunchesAndChargesTheTakers() {
        ledger.reallocate(Set.of(11L, 12L, 13L));

        assertThat(hari1.getStatus()).isEqualTo(ShareStatus.PAID);
        assertThat(hari2.getStatus()).isEqualTo(ShareStatus.PAID);
        // Ram paid 420: his 400 lunch first, then 20 of the 50 he took over.
        assertThat(ramLunch.getStatus()).isEqualTo(ShareStatus.PAID);
        HandoverPart ramPart = handover.getParts().get(0);
        assertThat(ramPart.getStatus()).isEqualTo(ShareStatus.PARTIAL);
        assertThat(ramPart.getPaidAmount()).isEqualByComparingTo("20");
        assertThat(handover.getParts().get(1).getStatus()).isEqualTo(ShareStatus.PENDING);
    }

    @Test
    void totalsMoveTheBalanceOntoTheTakers() {
        when(shares.aggregatesByColleague(anyCollection())).thenReturn(List.of(
                new Object[]{11L, rs("90"), rs("90"), 0L, LocalDate.of(2026, 12, 2)},
                new Object[]{12L, rs("400"), rs("400"), 0L, LocalDate.of(2026, 12, 3)}));
        when(handoverParts.aggregatesByColleague(anyCollection())).thenReturn(List.of(
                new Object[]{12L, rs("50"), 1L}, new Object[]{13L, rs("40"), 1L}));
        when(payments.sumsByColleague(anyCollection())).thenReturn(List.<Object[]>of(new Object[]{12L, rs("420")}));
        when(handovers.sumsGivenBy(anyCollection())).thenReturn(List.<Object[]>of(new Object[]{11L, rs("90")}));

        var totals = ledger.totalsFor(List.of(hari, ram, shyam));

        Totals h = totals.get(11L);
        assertThat(h.totalOwed()).isEqualByComparingTo("90");
        assertThat(h.handedOver()).isEqualByComparingTo("90");
        assertThat(h.balance()).isEqualByComparingTo("0");
        assertThat(totals.get(12L).balance()).isEqualByComparingTo("30");
        assertThat(totals.get(12L).takenOver()).isEqualByComparingTo("50");
        assertThat(totals.get(13L).balance()).isEqualByComparingTo("40");
        assertThat(totals.get(13L).unpaidCount()).isEqualTo(1);
    }

    @Test
    void takersHistoryShowsWhatTheGuestHadAndWhoShared() {
        ledger.reallocate(Set.of(11L, 12L, 13L));
        Ledger l = ledger.ledger(shyam);

        assertThat(l.entries()).hasSize(1);
        LedgerEntry e = l.entries().get(0);
        assertThat(e.type()).isEqualTo(EntryType.HANDOVER_IN);
        assertThat(e.title()).isEqualTo("Took over Hari's tab");
        assertThat(e.charge()).isEqualByComparingTo("40");
        assertThat(e.balanceAfter()).isEqualByComparingTo("40");
        assertThat(e.handover().parties()).extracting(LedgerDtos.HandoverParty::name).containsExactly("Ram", "Shyam");
        assertThat(e.handover().covers()).extracting(LedgerDtos.CoveredEntry::amount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(rs("60"), rs("30"));
        assertThat(e.handover().covers().get(0).title()).isEqualTo("Bajeko Sekuwa");
    }

    @Test
    void guestsHistoryEndsSettledAfterTheHandover() {
        ledger.reallocate(Set.of(11L));
        Ledger l = ledger.ledger(hari);

        assertThat(l.entries()).extracting(LedgerEntry::type)
                .containsExactly(EntryType.LUNCH, EntryType.LUNCH, EntryType.HANDOVER_OUT);
        LedgerEntry out = l.entries().get(2);
        assertThat(out.payment()).isEqualByComparingTo("90");
        assertThat(out.balanceAfter()).isEqualByComparingTo("0");
    }
}
