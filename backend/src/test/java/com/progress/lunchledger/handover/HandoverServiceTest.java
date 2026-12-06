package com.progress.lunchledger.handover;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.HandoverChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.handover.HandoverDtos.HandoverRequest;
import com.progress.lunchledger.handover.HandoverDtos.HandoverResponse;
import com.progress.lunchledger.handover.HandoverDtos.PartRequest;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HandoverServiceTest {

    private static final long OWNER = 1L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    @Mock
    private HandoverRepository handovers;
    @Mock
    private ColleagueRepository colleagues;
    @Mock
    private UserRepository users;
    @Mock
    private LedgerService ledger;
    @Mock
    private ApplicationEventPublisher events;

    private HandoverService service;

    private final Colleague me = colleague(10, "Me", true);
    private final Colleague hari = colleague(11, "Hari", false);
    private final Colleague ram = colleague(12, "Ram", false);
    private final Colleague shyam = colleague(13, "Shyam", false);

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

    private static Totals owing(String balance) {
        return new Totals(rs(balance), rs("0"), rs("0"), rs("0"), rs(balance), 1, null);
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.ofHoursMinutes(5, 45)), ZoneId.of("Asia/Kathmandu"));
        service = new HandoverService(handovers, colleagues, users, ledger, clock, events);
        when(users.getReferenceById(OWNER)).thenReturn(new User());
        for (Colleague c : List.of(me, hari, ram, shyam)) {
            when(colleagues.findOwned(c.getId(), OWNER)).thenReturn(Optional.of(c));
        }
        when(colleagues.findOwnedIn(eq(OWNER), anyCollection())).thenAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(1);
            return List.of(me, hari, ram, shyam).stream().filter(c -> ids.contains(c.getId())).toList();
        });
        when(ledger.totalsFor(hari)).thenReturn(owing("90"));
    }

    private static HandoverRequest req(Long from, PartRequest... parts) {
        return new HandoverRequest(from, null, null, List.of(parts));
    }

    private static PartRequest part(Colleague c, String amount) {
        return new PartRequest(c.getId(), rs(amount));
    }

    @Test
    void splitsTheGuestsTabAndReallocatesEveryoneInvolved() {
        HandoverResponse res = service.create(OWNER, req(11L, part(ram, "50"), part(shyam, "40")));

        assertThat(res.total()).isEqualByComparingTo("90");
        assertThat(res.handedOn()).isEqualTo(TODAY);
        assertThat(res.parts()).extracting(HandoverDtos.PartResponse::name).containsExactly("Ram", "Shyam");
        verify(handovers).save(any(Handover.class));
        verify(ledger).reallocate(Set.of(11L, 12L, 13L));
    }

    @Test
    void partialHandoverIsAllowedAndMeCanTakeAPart() {
        HandoverResponse res = service.create(OWNER, req(11L, part(me, "30")));
        assertThat(res.total()).isEqualByComparingTo("30");
        assertThat(res.parts().get(0).self()).isTrue();
    }

    @Test
    void cannotHandOverMoreThanIsOwed() {
        assertThatThrownBy(() -> service.create(OWNER, req(11L, part(ram, "50"), part(shyam, "40.01"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("more than Hari owes");
        verify(handovers, never()).save(any());
    }

    @Test
    void cannotHandOverASettledTab() {
        when(ledger.totalsFor(hari)).thenReturn(owing("0"));
        assertThatThrownBy(() -> service.create(OWNER, req(11L, part(ram, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("nothing outstanding");
    }

    @Test
    void theGuestCannotTakeTheirOwnTab() {
        assertThatThrownBy(() -> service.create(OWNER, req(11L, part(hari, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("their own tab");
    }

    @Test
    void eachTakerOnlyOnce() {
        assertThatThrownBy(() -> service.create(OWNER, req(11L, part(ram, "10"), part(ram, "20"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("only be listed once");
    }

    @Test
    void myOwnTabCannotBeHandedOver() {
        assertThatThrownBy(() -> service.create(OWNER, req(10L, part(ram, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("never owed");
    }

    @Test
    void archivedColleaguesCannotTakeANewPart() {
        shyam.setArchived(true);
        assertThatThrownBy(() -> service.create(OWNER, req(11L, part(shyam, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("archived");
    }

    @Test
    void futureDatesAreRejected() {
        HandoverRequest r = new HandoverRequest(11L, TODAY.plusDays(1), null, List.of(part(ram, "10")));
        assertThatThrownBy(() -> service.create(OWNER, r))
                .isInstanceOf(ApiException.class).hasMessageContaining("future");
    }

    @Test
    void someoneElsesColleagueIsNotFound() {
        PartRequest stranger = new PartRequest(99L, rs("10"));
        assertThatThrownBy(() -> service.create(OWNER, req(11L, stranger)))
                .isInstanceOf(ApiException.class).hasMessageContaining("not found");
    }

    private Handover existing() {
        Handover h = new Handover();
        h.setId(5L);
        h.setFromColleague(hari);
        h.setHandedOn(TODAY.minusDays(1));
        for (Object[] p : new Object[][]{{ram, "50"}, {shyam, "40"}}) {
            HandoverPart hp = new HandoverPart();
            hp.setHandover(h);
            hp.setColleague((Colleague) p[0]);
            hp.setAmount(rs((String) p[1]));
            hp.setPaidAmount(rs("0"));
            hp.setStatus(ShareStatus.PENDING);
            h.getParts().add(hp);
        }
        return h;
    }

    @Test
    void editingCountsTheHandoverItselfAsAvailable() {
        Handover h = existing();
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        // After the existing 90 handover Hari owes nothing; editing can still redistribute those 90.
        when(ledger.totalsFor(hari)).thenReturn(owing("0"));

        HandoverResponse res = service.update(OWNER, 5L, req(11L, part(ram, "45"), part(shyam, "45")));

        assertThat(res.total()).isEqualByComparingTo("90");
        HandoverPart ramPart = h.getParts().get(0);
        assertThat(ramPart.getAmount()).isEqualByComparingTo("45");
        assertThat(h.getParts()).hasSize(2);
    }

    @Test
    void editingCanSwapTakersAndReallocatesOldAndNew() {
        Handover h = existing();
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        when(ledger.totalsFor(hari)).thenReturn(owing("0"));

        service.update(OWNER, 5L, req(11L, part(ram, "50"), part(me, "40")));

        assertThat(h.getParts()).extracting(p -> p.getColleague().getName()).containsExactly("Ram", "Me");
        verify(ledger).reallocate(Set.of(10L, 11L, 12L, 13L));
    }

    @Test
    void anArchivedTakerAlreadyOnTheHandoverCanStay() {
        Handover h = existing();
        shyam.setArchived(true);
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        when(ledger.totalsFor(hari)).thenReturn(owing("0"));

        HandoverResponse res = service.update(OWNER, 5L, req(11L, part(ram, "60"), part(shyam, "30")));
        assertThat(res.parts().get(1).archived()).isTrue();
    }

    @Test
    void editingCannotMoveToAnotherTab() {
        Handover h = existing();
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        assertThatThrownBy(() -> service.update(OWNER, 5L, req(12L, part(shyam, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("another colleague's tab");
    }

    @Test
    void deletingReallocatesTheGuestAndTakers() {
        Handover h = existing();
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        service.delete(OWNER, 5L);
        verify(handovers).delete(h);
        verify(ledger).reallocate(Set.of(11L, 12L, 13L));
        HandoverChanged e = published();
        assertThat(e.change()).isEqualTo(Change.DELETED);
        assertThat(e.before()).containsOnlyKeys(12L, 13L);
        assertThat(e.after()).isEmpty();
    }

    private HandoverChanged published() {
        ArgumentCaptor<Object> c = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(c.capture());
        return (HandoverChanged) c.getValue();
    }

    @Test
    void creatingPublishesWhoTookWhat() {
        service.create(OWNER, req(11L, part(ram, "50"), part(shyam, "40")));

        HandoverChanged e = published();
        assertThat(e.change()).isEqualTo(Change.CREATED);
        assertThat(e.giverId()).isEqualTo(11L);
        assertThat(e.before()).isEmpty();
        assertThat(e.after()).isEqualTo(Map.of(12L, rs("50.00"), 13L, rs("40.00")));
    }

    @Test
    void editingPublishesTheAmountsBeforeAndAfter() {
        Handover h = existing();
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));
        when(ledger.totalsFor(hari)).thenReturn(owing("0"));

        service.update(OWNER, 5L, req(11L, part(ram, "50"), part(me, "40")));

        HandoverChanged e = published();
        assertThat(e.change()).isEqualTo(Change.UPDATED);
        assertThat(e.before()).isEqualTo(Map.of(12L, rs("50"), 13L, rs("40")));
        assertThat(e.after()).isEqualTo(Map.of(12L, rs("50.00"), 10L, rs("40.00")));
    }

    @Test
    void aHandoverMadeOnALunchIsChangedOnlyThroughTheLunch() {
        Handover h = existing();
        Lunch lunch = new Lunch();
        lunch.setId(3L);
        h.setLunch(lunch);
        when(handovers.findOwned(5L, OWNER)).thenReturn(Optional.of(h));

        assertThatThrownBy(() -> service.update(OWNER, 5L, req(11L, part(ram, "10"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("Edit that lunch");
        assertThatThrownBy(() -> service.delete(OWNER, 5L))
                .isInstanceOf(ApiException.class).hasMessageContaining("Edit that lunch");
        verify(handovers, never()).delete(any());
    }
}
