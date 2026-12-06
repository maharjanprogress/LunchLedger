package com.progress.lunchledger.lunch;

import com.progress.lunchledger.activity.ActivityEvents.LunchSaved;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverDtos.PartRequest;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.lunch.LunchDtos.LunchDetail;
import com.progress.lunchledger.lunch.LunchDtos.LunchHandoverRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchLineRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchRequest;
import com.progress.lunchledger.restaurant.FoodItemRepository;
import com.progress.lunchledger.restaurant.Restaurant;
import com.progress.lunchledger.restaurant.RestaurantRepository;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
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

/** Handing over part of someone's share while recording a lunch: Kapil's 200, Babita takes 90. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LunchServiceHandoverTest {

    private static final long OWNER = 1L;
    private static final LocalDate DAY = LocalDate.of(2026, 12, 6);

    @Mock
    private LunchRepository lunches;
    @Mock
    private LunchItemRepository lunchItems;
    @Mock
    private LunchShareRepository lunchShares;
    @Mock
    private RestaurantRepository restaurants;
    @Mock
    private FoodItemRepository foodItems;
    @Mock
    private ColleagueRepository colleagues;
    @Mock
    private UserRepository users;
    @Mock
    private HandoverPartRepository handoverParts;
    @Mock
    private LedgerService ledger;
    @Mock
    private ApplicationEventPublisher events;
    @InjectMocks
    private LunchService service;

    private final Colleague me = colleague(10, "Me", true);
    private final Colleague kapil = colleague(21, "Kapil", false);
    private final Colleague babita = colleague(22, "Babita", false);
    private final Colleague ram = colleague(23, "Ram", false);
    private final Restaurant cafe = new Restaurant();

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

    @BeforeEach
    void setUp() {
        cafe.setId(5L);
        cafe.setName("Himalayan Java");
        when(restaurants.findOwned(5L, OWNER)).thenReturn(Optional.of(cafe));
        when(users.getReferenceById(OWNER)).thenReturn(new User());
        when(colleagues.findOwnedIn(eq(OWNER), anyCollection())).thenAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(1);
            return List.of(me, kapil, babita, ram).stream().filter(c -> ids.contains(c.getId())).toList();
        });
    }

    private static LunchLineRequest line(Colleague c, String name, String price) {
        return new LunchLineRequest(c.getId(), null, name, rs(price), 1);
    }

    private static LunchHandoverRequest handover(Colleague from, Colleague to, String amount) {
        return new LunchHandoverRequest(from.getId(), List.of(new PartRequest(to.getId(), rs(amount))));
    }

    private LunchRequest req(List<LunchHandoverRequest> handovers) {
        return new LunchRequest(5L, DAY, null,
                List.of(line(me, "Thali", "300"), line(kapil, "Chicken momo", "200")), handovers);
    }

    private Lunch saved() {
        ArgumentCaptor<Lunch> c = ArgumentCaptor.forClass(Lunch.class);
        verify(lunches).save(c.capture());
        return c.getValue();
    }

    @Test
    void handingOverPartOfAShareMakesAHandoverOnTheLunch() {
        LunchDetail d = service.create(OWNER, req(List.of(handover(kapil, babita, "90"))));

        Lunch lunch = saved();
        assertThat(lunch.getHandovers()).hasSize(1);
        Handover h = lunch.getHandovers().getFirst();
        assertThat(h.getLunch()).isSameAs(lunch);
        assertThat(h.getFromColleague()).isSameAs(kapil);
        assertThat(h.getHandedOn()).isEqualTo(DAY);
        assertThat(h.getParts()).singleElement().satisfies(p -> {
            assertThat(p.getColleague()).isSameAs(babita);
            assertThat(p.getAmount()).isEqualByComparingTo("90");
        });
        verify(ledger).reallocate(Set.of(10L, 21L, 22L));

        assertThat(d.participants()).filteredOn(p -> p.colleagueId() == 21L).singleElement()
                .satisfies(p -> assertThat(p.handedOver()).isEqualByComparingTo("90"));
        assertThat(d.handovers()).singleElement().satisfies(r -> {
            assertThat(r.fromName()).isEqualTo("Kapil");
            assertThat(r.parts()).extracting(LunchDtos.TakerResponse::name).containsExactly("Babita");
        });
        assertThat(LunchService.dues(lunch)).isEqualTo(Map.of(10L, rs("300.00"), 21L, rs("110.00"), 22L, rs("90.00")));
        verify(events).publishEvent(any(LunchSaved.class));
    }

    @Test
    void myOwnFoodCanBeHandedOver() {
        service.create(OWNER, req(List.of(handover(me, kapil, "120"))));
        assertThat(LunchService.dues(saved())).isEqualTo(Map.of(10L, rs("180.00"), 21L, rs("320.00")));
    }

    @Test
    void cannotHandOverMoreThanTheShare() {
        assertThatThrownBy(() -> service.create(OWNER, req(List.of(handover(kapil, babita, "200.01")))))
                .isInstanceOf(ApiException.class).hasMessageContaining("more than Kapil's share of Rs. 200.00");
        verify(lunches, never()).save(any());
    }

    @Test
    void onlySomeoneOnTheLunchCanHandOver() {
        assertThatThrownBy(() -> service.create(OWNER, req(List.of(handover(ram, babita, "10")))))
                .isInstanceOf(ApiException.class).hasMessageContaining("food on this lunch");
    }

    @Test
    void theGiverCannotTakeTheirOwnShare() {
        assertThatThrownBy(() -> service.create(OWNER, req(List.of(handover(kapil, kapil, "10")))))
                .isInstanceOf(ApiException.class).hasMessageContaining("their own share");
    }

    @Test
    void eachShareIsHandedOverOnce() {
        assertThatThrownBy(() -> service.create(OWNER, req(List.of(handover(kapil, babita, "10"), handover(kapil, ram, "10")))))
                .isInstanceOf(ApiException.class).hasMessageContaining("only be handed over once");
    }

    @Test
    void archivedPeopleCannotTakeANewPart() {
        babita.setArchived(true);
        assertThatThrownBy(() -> service.create(OWNER, req(List.of(handover(kapil, babita, "10")))))
                .isInstanceOf(ApiException.class).hasMessageContaining("archived");
    }

    /** An existing lunch with Kapil's 90 handed to Babita. */
    private Lunch existing() {
        Lunch lunch = new Lunch();
        lunch.setId(7L);
        lunch.setOwner(new User());
        lunch.setRestaurant(cafe);
        lunch.setLunchDate(DAY);
        when(lunches.findOwned(7L, OWNER)).thenReturn(Optional.of(lunch));
        when(lunches.save(any())).thenAnswer(inv -> inv.getArgument(0));
        // Build it the way a save would.
        service.create(OWNER, req(List.of(handover(kapil, babita, "90"))));
        Lunch built = saved();
        lunch.getItems().addAll(built.getItems());
        lunch.getItems().forEach(i -> i.setLunch(lunch));
        lunch.getShares().addAll(built.getShares());
        lunch.getShares().forEach(s -> s.setLunch(lunch));
        lunch.getHandovers().addAll(built.getHandovers());
        lunch.getHandovers().forEach(h -> h.setLunch(lunch));
        org.mockito.Mockito.clearInvocations(events, ledger);
        return lunch;
    }

    @Test
    void editingKeepsTheHandoverRowAndReportsWhatEachPersonOwedBefore() {
        Lunch lunch = existing();
        Handover before = lunch.getHandovers().getFirst();

        service.update(OWNER, 7L, req(List.of(handover(kapil, babita, "60"))));

        assertThat(lunch.getHandovers()).singleElement().isSameAs(before);
        assertThat(before.getParts().getFirst().getAmount()).isEqualByComparingTo("60");
        ArgumentCaptor<LunchSaved> e = ArgumentCaptor.forClass(LunchSaved.class);
        verify(events).publishEvent(e.capture());
        assertThat(e.getValue().created()).isFalse();
        assertThat(e.getValue().before()).isEqualTo(Map.of(10L, rs("300.00"), 21L, rs("110.00"), 22L, rs("90.00")));
    }

    @Test
    void droppingTheHandoverStillReallocatesTheFormerTaker() {
        Lunch lunch = existing();

        service.update(OWNER, 7L, req(null));

        assertThat(lunch.getHandovers()).isEmpty();
        verify(ledger).reallocate(Set.of(10L, 21L, 22L));
    }
}
