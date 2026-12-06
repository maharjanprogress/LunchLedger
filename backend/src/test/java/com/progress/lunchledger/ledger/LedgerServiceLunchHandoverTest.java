package com.progress.lunchledger.ledger;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.handover.HandoverRepository;
import com.progress.lunchledger.ledger.LedgerDtos.CoveredEntry;
import com.progress.lunchledger.ledger.LedgerDtos.EntryType;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerEntry;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.lunch.LunchItemRepository;
import com.progress.lunchledger.lunch.LunchShare;
import com.progress.lunchledger.lunch.LunchShareRepository;
import com.progress.lunchledger.payment.PaymentRepository;
import com.progress.lunchledger.restaurant.Restaurant;
import com.progress.lunchledger.user.User;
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

/**
 * Handovers made on a lunch. Kapil still owes 150 from Dec 1. On Dec 7 his dish is 200 and Babita takes
 * 90 of it on that lunch, so the 90 pays off the Dec 7 share, not the older one.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LedgerServiceLunchHandoverTest {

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

    private final User owner = new User();
    private final Colleague me = colleague(10, "Me", true);
    private final Colleague kapil = colleague(21, "Kapil", false);
    private final Colleague babita = colleague(22, "Babita", false);
    private final Restaurant cafe = new Restaurant();

    private Lunch dec1, dec7;
    private LunchShare kapilOld, kapilNew, mine;
    private Handover onDec7;

    private static Colleague colleague(long id, String name, boolean self) {
        Colleague c = new Colleague();
        c.setId(id);
        c.setName(name);
        c.setSelf(self);
        return c;
    }

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    private Lunch lunch(long id, LocalDate date) {
        Lunch l = new Lunch();
        l.setId(id);
        l.setLunchDate(date);
        l.setRestaurant(cafe);
        return l;
    }

    private static LunchShare share(Lunch l, Colleague c, String amount) {
        LunchShare s = new LunchShare();
        s.setLunch(l);
        s.setColleague(c);
        s.setAmount(rs(amount));
        s.setPaidAmount(rs("0"));
        s.setStatus(ShareStatus.PENDING);
        return s;
    }

    private Handover handover(long id, Lunch l, Colleague from, Colleague to, String amount) {
        Handover h = new Handover();
        h.setId(id);
        h.setOwner(owner);
        h.setLunch(l);
        h.setFromColleague(from);
        h.setHandedOn(l.getLunchDate());
        HandoverPart p = new HandoverPart();
        p.setHandover(h);
        p.setColleague(to);
        p.setAmount(rs(amount));
        p.setPaidAmount(rs("0"));
        p.setStatus(ShareStatus.PENDING);
        h.getParts().add(p);
        return h;
    }

    @BeforeEach
    void setUp() {
        owner.setFullName("Progress Maharjan");
        cafe.setName("Himalayan Java");
        dec1 = lunch(1, LocalDate.of(2026, 12, 1));
        dec7 = lunch(2, LocalDate.of(2026, 12, 7));
        kapilOld = share(dec1, kapil, "150");
        kapilNew = share(dec7, kapil, "200");
        mine = share(dec7, me, "300");
        onDec7 = handover(5, dec7, kapil, babita, "90");

        when(shares.findByColleagueOldestFirst(21L)).thenReturn(List.of(kapilOld, kapilNew));
        when(shares.findByColleagueOldestFirst(22L)).thenReturn(List.of());
        when(shares.findByColleagueOldestFirst(10L)).thenReturn(List.of(mine));
        when(handoverParts.findTakenBy(anyLong())).thenReturn(List.of());
        when(handoverParts.findTakenBy(22L)).thenReturn(List.of(onDec7.getParts().get(0)));
        when(handovers.findGivenBy(anyLong())).thenReturn(List.of());
        when(handovers.findGivenBy(21L)).thenReturn(List.of(onDec7));
        when(handovers.findWithParts(anyCollection())).thenAnswer(inv -> List.of(onDec7));
        when(payments.sumByColleague(anyLong())).thenReturn(rs("0"));
        when(payments.findByColleague(anyLong())).thenReturn(List.of());
        when(items.findByColleague(anyLong())).thenReturn(List.of());
        when(colleagues.findAllById(any())).thenAnswer(inv -> {
            List<Colleague> out = new ArrayList<>();
            for (Object id : (Iterable<?>) inv.getArgument(0)) {
                out.add(List.of(me, kapil, babita).stream().filter(c -> c.getId().equals(id)).findFirst().orElseThrow());
            }
            return out;
        });
    }

    @Test
    void theHandedOverPartPaysOffThatLunchNotTheOldest() {
        ledger.reallocate(Set.of(21L, 22L));

        assertThat(kapilOld.getStatus()).isEqualTo(ShareStatus.PENDING);
        assertThat(kapilNew.getPaidAmount()).isEqualByComparingTo("90");
        assertThat(kapilNew.getStatus()).isEqualTo(ShareStatus.PARTIAL);
        assertThat(onDec7.getParts().get(0).getStatus()).isEqualTo(ShareStatus.PENDING);
    }

    @Test
    void paymentsStillSettleTheOldestFirst() {
        when(payments.sumByColleague(21L)).thenReturn(rs("200"));

        ledger.reallocate(Set.of(21L));

        assertThat(kapilOld.getStatus()).isEqualTo(ShareStatus.PAID);
        assertThat(kapilNew.getPaidAmount()).isEqualByComparingTo("140");
    }

    @Test
    void theTakerSeesExactlyThatLunch() {
        ledger.reallocate(Set.of(21L, 22L));
        LedgerEntry e = ledger.ledger(babita).entries().getFirst();

        assertThat(e.type()).isEqualTo(EntryType.HANDOVER_IN);
        assertThat(e.title()).isEqualTo("Took over part of Kapil's lunch");
        assertThat(e.date()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(e.handover().lunchId()).isEqualTo(2L);
        assertThat(e.handover().covers()).hasSize(1);
        CoveredEntry c = e.handover().covers().getFirst();
        assertThat(c.date()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(c.amount()).isEqualByComparingTo("90");
    }

    @Test
    void myOwnFoodCanBeHandedToAColleague() {
        Handover fromMe = handover(6, dec7, me, kapil, "120");
        when(handovers.findGivenBy(10L)).thenReturn(List.of(fromMe));
        when(handoverParts.findTakenBy(21L)).thenReturn(List.of(fromMe.getParts().getFirst()));
        when(handovers.findWithParts(anyCollection())).thenReturn(List.of(fromMe));

        ledger.reallocate(Set.of(10L, 21L));

        assertThat(mine.getStatus()).isEqualTo(ShareStatus.SELF);
        assertThat(fromMe.getParts().getFirst().getStatus()).isEqualTo(ShareStatus.PENDING);
        LedgerEntry taken = ledger.ledger(kapil).entries().stream()
                .filter(x -> x.type() == EntryType.HANDOVER_IN).findFirst().orElseThrow();
        assertThat(taken.title()).isEqualTo("Took over part of Progress Maharjan's lunch");
        assertThat(taken.handover().fromSelf()).isTrue();
        assertThat(taken.handover().covers().getFirst().amount()).isEqualByComparingTo("120");
    }
}
