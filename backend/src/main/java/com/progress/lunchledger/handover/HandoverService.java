package com.progress.lunchledger.handover;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.HandoverChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.handover.HandoverDtos.HandoverRequest;
import com.progress.lunchledger.handover.HandoverDtos.HandoverResponse;
import com.progress.lunchledger.handover.HandoverDtos.PartRequest;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Moving part of one colleague's balance onto others who take responsibility for it. */
@Service
@RequiredArgsConstructor
public class HandoverService {

    private final HandoverRepository handovers;
    private final ColleagueRepository colleagues;
    private final UserRepository users;
    private final LedgerService ledger;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public HandoverResponse get(Long ownerId, Long id) {
        return HandoverResponse.of(owned(ownerId, id));
    }

    @Transactional
    public HandoverResponse create(Long ownerId, HandoverRequest req) {
        Colleague from = colleagues.findOwned(req.fromColleagueId(), ownerId)
                .orElseThrow(() -> ApiException.notFound("Colleague"));
        Handover h = new Handover();
        h.setOwner(users.getReferenceById(ownerId));
        h.setFromColleague(from);
        apply(ownerId, h, req, Set.of(), Money.ZERO);
        handovers.save(h);
        handovers.flush();
        ledger.reallocate(affected(h, Set.of()));
        events.publishEvent(new HandoverChanged(Change.CREATED, from.getId(), h.getHandedOn(), Map.of(), amounts(h)));
        return HandoverResponse.of(h);
    }

    @Transactional
    public HandoverResponse update(Long ownerId, Long id, HandoverRequest req) {
        Handover h = owned(ownerId, id);
        requireStandalone(h);
        if (!h.getFromColleague().getId().equals(req.fromColleagueId())) {
            throw ApiException.badRequest("A handover can't move to another colleague's tab. Delete it and make a new one.");
        }
        Set<Long> before = h.getParts().stream().map(p -> p.getColleague().getId()).collect(Collectors.toSet());
        Map<Long, BigDecimal> beforeAmounts = amounts(h);
        apply(ownerId, h, req, before, Money.of(h.total()));
        handovers.flush();
        ledger.reallocate(affected(h, before));
        events.publishEvent(new HandoverChanged(Change.UPDATED, h.getFromColleague().getId(), h.getHandedOn(),
                beforeAmounts, amounts(h)));
        return HandoverResponse.of(h);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Handover h = owned(ownerId, id);
        requireStandalone(h);
        Set<Long> ids = affected(h, Set.of());
        HandoverChanged event = new HandoverChanged(Change.DELETED, h.getFromColleague().getId(), h.getHandedOn(),
                amounts(h), Map.of());
        handovers.delete(h);
        handovers.flush();
        ledger.reallocate(ids);
        events.publishEvent(event);
    }

    /** A handover made on a lunch belongs to that lunch: only the lunch editor changes it. */
    private static void requireStandalone(Handover h) {
        if (h.getLunch() != null) {
            throw ApiException.badRequest("This was handed over on a lunch. Edit that lunch to change it.");
        }
    }

    /** Taker → amount. */
    private static Map<Long, BigDecimal> amounts(Handover h) {
        return h.getParts().stream().collect(Collectors.toMap(p -> p.getColleague().getId(), HandoverPart::getAmount));
    }

    /**
     * @param keepIds  takers already on this handover (still allowed if archived since)
     * @param existing this handover's current total, which is already off the giver's balance
     */
    private void apply(Long ownerId, Handover h, HandoverRequest req, Set<Long> keepIds, BigDecimal existing) {
        Colleague from = h.getFromColleague();
        if (from.isSelf()) {
            throw ApiException.badRequest("Your own food is never owed, so there's nothing to hand over");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate handedOn = req.handedOn() == null ? today : req.handedOn();
        if (handedOn.isAfter(today)) {
            throw ApiException.badRequest("Handover date can't be in the future");
        }

        Map<Long, BigDecimal> amounts = new HashMap<>();
        for (PartRequest p : req.parts()) {
            if (amounts.put(p.colleagueId(), Money.of(p.amount())) != null) {
                throw ApiException.badRequest("Each person can only be listed once");
            }
        }
        if (amounts.containsKey(from.getId())) {
            throw ApiException.badRequest(from.getName() + " can't take over their own tab");
        }
        Map<Long, Colleague> takers = colleagues.findOwnedIn(ownerId, amounts.keySet()).stream()
                .collect(Collectors.toMap(Colleague::getId, Function.identity()));
        if (takers.size() != amounts.size()) {
            throw ApiException.notFound("Colleague");
        }
        for (Colleague t : takers.values()) {
            if (t.isArchived() && !keepIds.contains(t.getId())) {
                throw ApiException.badRequest(t.getName() + " is archived. Restore them first.");
            }
        }

        BigDecimal total = amounts.values().stream().reduce(Money.ZERO, BigDecimal::add);
        BigDecimal available = Money.of(ledger.totalsFor(from).balance().add(existing));
        if (available.signum() <= 0) {
            throw ApiException.badRequest(from.getName() + " has nothing outstanding to hand over");
        }
        if (total.compareTo(available) > 0) {
            throw ApiException.badRequest("That's more than " + from.getName() + " owes. At most "
                    + "Rs. " + available.toPlainString() + " can be handed over.");
        }

        h.setHandedOn(handedOn);
        h.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());

        // Keep existing part rows where the taker stays, so ids are stable; reallocate fixes paid/status.
        h.getParts().removeIf(p -> !amounts.containsKey(p.getColleague().getId()));
        Set<Long> present = new HashSet<>();
        for (HandoverPart p : h.getParts()) {
            p.setAmount(amounts.get(p.getColleague().getId()));
            present.add(p.getColleague().getId());
        }
        for (PartRequest pr : req.parts()) {
            if (present.contains(pr.colleagueId())) {
                continue;
            }
            HandoverPart p = new HandoverPart();
            p.setHandover(h);
            p.setColleague(takers.get(pr.colleagueId()));
            p.setAmount(amounts.get(pr.colleagueId()));
            p.setPaidAmount(Money.ZERO);
            p.setStatus(ShareStatus.PENDING);
            h.getParts().add(p);
        }
    }

    private static Set<Long> affected(Handover h, Set<Long> previousTakers) {
        Set<Long> ids = new HashSet<>(previousTakers);
        ids.add(h.getFromColleague().getId());
        h.getParts().forEach(p -> ids.add(p.getColleague().getId()));
        return ids;
    }

    private Handover owned(Long ownerId, Long id) {
        return handovers.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("Handover"));
    }
}
