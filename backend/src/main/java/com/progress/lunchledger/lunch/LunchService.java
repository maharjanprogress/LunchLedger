package com.progress.lunchledger.lunch;

import com.progress.lunchledger.activity.ActivityEvents.LunchSaved;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverDtos.PartRequest;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.LunchDtos.LineResponse;
import com.progress.lunchledger.lunch.LunchDtos.LunchDetail;
import com.progress.lunchledger.lunch.LunchDtos.LunchHandoverRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchHandoverResponse;
import com.progress.lunchledger.lunch.LunchDtos.LunchLineRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchStatus;
import com.progress.lunchledger.lunch.LunchDtos.LunchSummary;
import com.progress.lunchledger.lunch.LunchDtos.ParticipantResponse;
import com.progress.lunchledger.lunch.LunchDtos.TakerResponse;
import com.progress.lunchledger.restaurant.FoodItem;
import com.progress.lunchledger.restaurant.FoodItemRepository;
import com.progress.lunchledger.restaurant.Restaurant;
import com.progress.lunchledger.restaurant.RestaurantRepository;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LunchService {

    public static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);
    public static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    private final LunchRepository lunches;
    private final LunchItemRepository lunchItems;
    private final LunchShareRepository lunchShares;
    private final RestaurantRepository restaurants;
    private final FoodItemRepository foodItems;
    private final ColleagueRepository colleagues;
    private final UserRepository users;
    private final HandoverPartRepository handoverParts;
    private final LedgerService ledger;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public List<LunchSummary> list(Long ownerId, LocalDate from, LocalDate to, Long restaurantId) {
        List<Lunch> list = lunches.findInRange(ownerId, from == null ? MIN_DATE : from, to == null ? MAX_DATE : to);
        if (restaurantId != null) {
            list = list.stream().filter(l -> l.getRestaurant().getId().equals(restaurantId)).toList();
        }
        return summarize(list);
    }

    @Transactional(readOnly = true)
    public List<LunchSummary> recent(Long ownerId, int limit) {
        return summarize(lunches.findRecent(ownerId, PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public LunchDetail get(Long ownerId, Long id) {
        return detail(owned(ownerId, id));
    }

    @Transactional
    public LunchDetail create(Long ownerId, LunchRequest req) {
        Lunch lunch = new Lunch();
        lunch.setOwner(users.getReferenceById(ownerId));
        Set<Long> affected = apply(ownerId, lunch, req);
        lunches.save(lunch);
        lunches.flush();
        ledger.reallocate(affected);
        events.publishEvent(new LunchSaved(lunch.getId(), true, Map.of()));
        return detail(lunch);
    }

    @Transactional
    public LunchDetail update(Long ownerId, Long id, LunchRequest req) {
        Lunch lunch = owned(ownerId, id);
        Map<Long, BigDecimal> before = dues(lunch);
        Set<Long> affected = apply(ownerId, lunch, req);
        lunches.flush();
        ledger.reallocate(affected);
        events.publishEvent(new LunchSaved(lunch.getId(), false, before));
        return detail(lunch);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Lunch lunch = owned(ownerId, id);
        Set<Long> affected = new HashSet<>(dues(lunch).keySet());
        lunches.delete(lunch);
        lunches.flush();
        ledger.reallocate(affected);
    }

    /**
     * Per person, what this lunch adds to their balance: their food, less what others took over of it,
     * plus what they took over of someone else's. Everyone on the lunch or taking part of it is a key,
     * even at zero (food fully handed over). Includes "Me".
     */
    public static Map<Long, BigDecimal> dues(Lunch lunch) {
        Map<Long, BigDecimal> out = new HashMap<>();
        for (LunchShare s : lunch.getShares()) {
            out.merge(s.getColleague().getId(), s.getAmount(), BigDecimal::add);
        }
        for (Handover h : lunch.getHandovers()) {
            for (HandoverPart p : h.getParts()) {
                out.merge(h.getFromColleague().getId(), p.getAmount().negate(), BigDecimal::add);
                out.merge(p.getColleague().getId(), p.getAmount(), BigDecimal::add);
            }
        }
        out.replaceAll((k, v) -> Money.of(v));
        return out;
    }

    /** Replaces the lunch's lines and shares; returns every colleague whose balance may have changed. */
    private Set<Long> apply(Long ownerId, Lunch lunch, LunchRequest req) {
        Restaurant restaurant = restaurants.findOwned(req.restaurantId(), ownerId)
                .orElseThrow(() -> ApiException.notFound("Restaurant"));
        boolean restaurantChanged = lunch.getRestaurant() == null || !lunch.getRestaurant().getId().equals(restaurant.getId());
        if (restaurant.isArchived() && restaurantChanged) {
            throw ApiException.badRequest("That restaurant is archived. Restore it before adding lunches.");
        }

        Set<Long> existingColleagues = lunch.getItems().stream().map(i -> i.getColleague().getId()).collect(Collectors.toSet());
        Set<Long> existingFoodItems = restaurantChanged ? Set.of() : lunch.getItems().stream()
                .map(LunchItem::getFoodItem).filter(Objects::nonNull).map(FoodItem::getId).collect(Collectors.toSet());

        Set<Long> colleagueIds = req.items().stream().map(LunchLineRequest::colleagueId).collect(Collectors.toSet());
        Map<Long, Colleague> people = colleagues.findOwnedIn(ownerId, colleagueIds).stream()
                .collect(Collectors.toMap(Colleague::getId, Function.identity()));
        if (people.size() != colleagueIds.size()) {
            throw ApiException.notFound("Colleague");
        }
        for (Colleague c : people.values()) {
            if (c.isArchived() && !existingColleagues.contains(c.getId())) {
                throw ApiException.badRequest(c.getName() + " is archived. Restore them before adding them to a lunch.");
            }
        }

        Set<Long> foodIds = req.items().stream().map(LunchLineRequest::foodItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, FoodItem> menu = foodIds.isEmpty() ? Map.of() : foodItems.findInRestaurant(restaurant.getId(), foodIds)
                .stream().collect(Collectors.toMap(FoodItem::getId, Function.identity()));
        if (menu.size() != foodIds.size()) {
            throw ApiException.badRequest("Some items aren't on " + restaurant.getName() + "'s menu");
        }

        Set<Long> affected = new HashSet<>(dues(lunch).keySet());
        affected.addAll(colleagueIds);

        lunch.setRestaurant(restaurant);
        lunch.setLunchDate(req.lunchDate());
        lunch.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());

        lunch.getItems().clear();
        for (LunchLineRequest line : req.items()) {
            lunch.getItems().add(buildLine(lunch, line, people.get(line.colleagueId()),
                    line.foodItemId() == null ? null : menu.get(line.foodItemId()), existingFoodItems));
        }
        rebuildShares(lunch);
        affected.addAll(applyHandovers(ownerId, lunch, req.handovers() == null ? List.of() : req.handovers()));
        return affected;
    }

    /**
     * Replaces the lunch's handovers: each moves part of one person's share of this lunch onto others.
     * Existing handover and part rows are kept where the giver or taker stays, so ids are stable.
     *
     * @return everyone whose balance the handovers touch now
     */
    private Set<Long> applyHandovers(Long ownerId, Lunch lunch, List<LunchHandoverRequest> reqs) {
        Map<Long, LunchShare> shareBy = lunch.getShares().stream()
                .collect(Collectors.toMap(s -> s.getColleague().getId(), Function.identity()));
        Map<Long, LunchHandoverRequest> byGiver = new LinkedHashMap<>();
        Set<Long> takerIds = new HashSet<>();
        for (LunchHandoverRequest r : reqs) {
            if (!shareBy.containsKey(r.fromColleagueId())) {
                throw ApiException.badRequest("Only someone with food on this lunch can hand over part of their share");
            }
            if (byGiver.put(r.fromColleagueId(), r) != null) {
                throw ApiException.badRequest(possessive(shareBy.get(r.fromColleagueId()).getColleague())
                        + " share can only be handed over once");
            }
            r.parts().forEach(p -> takerIds.add(p.colleagueId()));
        }
        Map<Long, Colleague> takers = takerIds.isEmpty() ? Map.of() : colleagues.findOwnedIn(ownerId, takerIds).stream()
                .collect(Collectors.toMap(Colleague::getId, Function.identity()));
        if (takers.size() != takerIds.size()) {
            throw ApiException.notFound("Colleague");
        }

        Map<Long, Handover> existing = lunch.getHandovers().stream()
                .collect(Collectors.toMap(h -> h.getFromColleague().getId(), Function.identity()));
        lunch.getHandovers().removeIf(h -> !byGiver.containsKey(h.getFromColleague().getId()));

        Set<Long> affected = new HashSet<>();
        byGiver.forEach((giverId, r) -> {
            Colleague giver = shareBy.get(giverId).getColleague();
            Map<Long, BigDecimal> amounts = new LinkedHashMap<>();
            for (PartRequest p : r.parts()) {
                if (amounts.put(p.colleagueId(), Money.of(p.amount())) != null) {
                    throw ApiException.badRequest("Each person can only be listed once");
                }
            }
            if (amounts.containsKey(giverId)) {
                throw ApiException.badRequest(giver.isSelf() ? "You can't take over your own share"
                        : giver.getName() + " can't take over their own share");
            }
            BigDecimal share = Money.of(shareBy.get(giverId).getAmount());
            BigDecimal total = amounts.values().stream().reduce(Money.ZERO, BigDecimal::add);
            if (total.compareTo(share) > 0) {
                throw ApiException.badRequest("That's more than " + possessive(giver) + " share of Rs. "
                        + share.toPlainString() + " on this lunch");
            }

            Handover h = existing.get(giverId);
            if (h == null) {
                h = new Handover();
                h.setOwner(users.getReferenceById(ownerId));
                h.setFromColleague(giver);
                h.setLunch(lunch);
                lunch.getHandovers().add(h);
            }
            Set<Long> keep = h.getParts().stream().map(p -> p.getColleague().getId()).collect(Collectors.toSet());
            for (Long takerId : amounts.keySet()) {
                Colleague t = takers.get(takerId);
                if (t.isArchived() && !keep.contains(takerId)) {
                    throw ApiException.badRequest(t.getName() + " is archived. Restore them first.");
                }
            }
            h.setHandedOn(lunch.getLunchDate());
            h.setNote(null);
            h.getParts().removeIf(p -> !amounts.containsKey(p.getColleague().getId()));
            for (HandoverPart p : h.getParts()) {
                p.setAmount(amounts.get(p.getColleague().getId()));
            }
            for (Map.Entry<Long, BigDecimal> e : amounts.entrySet()) {
                if (keep.contains(e.getKey())) {
                    continue;
                }
                HandoverPart p = new HandoverPart();
                p.setHandover(h);
                p.setColleague(takers.get(e.getKey()));
                p.setAmount(e.getValue());
                p.setPaidAmount(Money.ZERO);
                p.setStatus(ShareStatus.PENDING);
                h.getParts().add(p);
            }
            affected.add(giverId);
            affected.addAll(amounts.keySet());
        });
        return affected;
    }

    /** "Kapil's", or "your" for "Me". */
    private static String possessive(Colleague c) {
        return c.isSelf() ? "your" : c.getName() + "'s";
    }

    private static LunchItem buildLine(Lunch lunch, LunchLineRequest req, Colleague who, FoodItem food, Set<Long> existingFoodItems) {
        LunchItem li = new LunchItem();
        li.setLunch(lunch);
        li.setColleague(who);
        String name;
        BigDecimal price;
        if (food != null) {
            if (food.isArchived() && !existingFoodItems.contains(food.getId())) {
                throw ApiException.badRequest(food.getName() + " is no longer on the menu");
            }
            li.setFoodItem(food);
            name = req.itemName() == null || req.itemName().isBlank() ? food.getName() : req.itemName().trim();
            price = req.unitPrice() == null ? food.getPrice() : req.unitPrice();
        } else {
            if (req.itemName() == null || req.itemName().isBlank() || req.unitPrice() == null) {
                throw ApiException.badRequest("Custom items need a name and a price");
            }
            name = req.itemName().trim();
            price = req.unitPrice();
        }
        li.setItemName(name);
        li.setUnitPrice(Money.of(price));
        li.setQuantity(req.quantity());
        li.setLineTotal(Money.of(li.getUnitPrice().multiply(BigDecimal.valueOf(req.quantity()))));
        return li;
    }

    /** One share per participant = sum of their lines. Paid amounts are filled in by the ledger. */
    private static void rebuildShares(Lunch lunch) {
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        Map<Long, Colleague> who = new LinkedHashMap<>();
        for (LunchItem li : lunch.getItems()) {
            totals.merge(li.getColleague().getId(), li.getLineTotal(), BigDecimal::add);
            who.putIfAbsent(li.getColleague().getId(), li.getColleague());
        }
        Map<Long, LunchShare> existing = lunch.getShares().stream()
                .collect(Collectors.toMap(s -> s.getColleague().getId(), Function.identity()));
        lunch.getShares().removeIf(s -> !totals.containsKey(s.getColleague().getId()));
        totals.forEach((colleagueId, amount) -> {
            LunchShare s = existing.get(colleagueId);
            if (s == null) {
                s = new LunchShare();
                s.setLunch(lunch);
                s.setColleague(who.get(colleagueId));
                s.setPaidAmount(Money.ZERO);
                s.setStatus(ShareStatus.PENDING);
                lunch.getShares().add(s);
            }
            s.setAmount(Money.of(amount));
        });
    }

    private Lunch owned(Long ownerId, Long id) {
        return lunches.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("Lunch"));
    }

    private List<LunchSummary> summarize(List<Lunch> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Lunch::getId).toList();
        Map<Long, Object[]> totals = lunchItems.totalsByLunch(ids).stream().collect(Collectors.toMap(r -> (Long) r[0], r -> r));
        Map<Long, List<Owed>> owed = new HashMap<>();
        Map<Long, List<Object[]>> partRows = handoverParts.moneyByLunch(ids).stream()
                .collect(Collectors.groupingBy(r -> (Long) r[0]));
        Map<Long, List<Object[]>> shareRows = lunchShares.moneyByLunch(ids).stream()
                .collect(Collectors.groupingBy(r -> (Long) r[0]));
        for (Long id : ids) {
            List<Object[]> parts = partRows.getOrDefault(id, List.of());
            Map<Long, BigDecimal> handed = new HashMap<>();
            parts.forEach(r -> handed.merge((Long) r[1], (BigDecimal) r[3], BigDecimal::add));
            List<Owed> o = new ArrayList<>();
            for (Object[] r : shareRows.getOrDefault(id, List.of())) {
                Owed.ofShare((BigDecimal) r[2], (BigDecimal) r[3], (ShareStatus) r[4],
                        handed.getOrDefault((Long) r[1], BigDecimal.ZERO)).ifPresent(o::add);
            }
            for (Object[] r : parts) {
                Owed.ofPart((BigDecimal) r[3], (BigDecimal) r[4], (ShareStatus) r[5]).ifPresent(o::add);
            }
            owed.put(id, o);
        }
        return list.stream().map(l -> {
            Object[] t = totals.get(l.getId());
            List<Owed> o = owed.get(l.getId());
            BigDecimal total = t == null ? Money.ZERO : Money.of((BigDecimal) t[1]);
            return new LunchSummary(l.getId(), l.getLunchDate(), l.getRestaurant().getId(), l.getRestaurant().getName(),
                    l.getNote(), total, outstanding(o),
                    t == null ? 0 : ((Number) t[2]).longValue(), t == null ? 0 : ((Number) t[3]).longValue(), statusOf(o));
        }).toList();
    }

    /**
     * Something still to be collected for a lunch: a colleague's share less what others took over of it on
     * the lunch, or a part someone took over. "Me" is never owed and fully handed-over shares owe nothing,
     * so neither appears.
     */
    record Owed(BigDecimal amount, BigDecimal paid) {

        /** {@code paidAmount} includes {@code handedOver}: that credit settles the share first. */
        static Optional<Owed> ofShare(BigDecimal amount, BigDecimal paidAmount, ShareStatus status, BigDecimal handedOver) {
            BigDecimal net = Money.of(amount.subtract(handedOver));
            if (status == ShareStatus.SELF || net.signum() <= 0) {
                return Optional.empty();
            }
            return Optional.of(new Owed(net, Money.of(paidAmount.subtract(handedOver).max(BigDecimal.ZERO).min(net))));
        }

        static Optional<Owed> ofPart(BigDecimal amount, BigDecimal paidAmount, ShareStatus status) {
            return status == ShareStatus.SELF ? Optional.empty()
                    : Optional.of(new Owed(Money.of(amount), Money.of(paidAmount)));
        }
    }

    static BigDecimal outstanding(List<Owed> owed) {
        return Money.of(owed.stream().map(o -> o.amount().subtract(o.paid())).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Settled when nothing is left to collect; Pending when nothing has been paid yet. */
    static LunchStatus statusOf(List<Owed> owed) {
        if (owed.stream().allMatch(o -> o.paid().compareTo(o.amount()) >= 0)) {
            return LunchStatus.SETTLED;
        }
        if (owed.stream().allMatch(o -> o.paid().signum() == 0)) {
            return LunchStatus.PENDING;
        }
        return LunchStatus.PARTIAL;
    }

    private LunchDetail detail(Lunch l) {
        Map<Long, LunchShare> shareBy = l.getShares().stream()
                .collect(Collectors.toMap(s -> s.getColleague().getId(), Function.identity()));
        Map<Long, List<LunchItem>> linesBy = l.getItems().stream()
                .collect(Collectors.groupingBy(i -> i.getColleague().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<Long, BigDecimal> handed = new HashMap<>();
        for (Handover h : l.getHandovers()) {
            handed.merge(h.getFromColleague().getId(), h.total(), BigDecimal::add);
        }

        List<ParticipantResponse> participants = linesBy.entrySet().stream().map(e -> {
            Colleague c = e.getValue().getFirst().getColleague();
            LunchShare s = shareBy.get(e.getKey());
            return new ParticipantResponse(c.getId(), c.getName(), c.isSelf(), c.isArchived(),
                    s.getAmount(), Money.of(handed.get(c.getId())), s.getPaidAmount(), s.getStatus(),
                    e.getValue().stream().map(i -> new LineResponse(i.getId(),
                            i.getFoodItem() == null ? null : i.getFoodItem().getId(),
                            i.getItemName(), i.getUnitPrice(), i.getQuantity(), i.getLineTotal())).toList());
        }).sorted(Comparator.comparing(ParticipantResponse::self).reversed()
                .thenComparing(p -> p.name().toLowerCase())).toList();

        List<Owed> owed = new ArrayList<>();
        for (LunchShare s : l.getShares()) {
            Owed.ofShare(s.getAmount(), s.getPaidAmount(), s.getStatus(), Money.of(handed.get(s.getColleague().getId())))
                    .ifPresent(owed::add);
        }
        List<LunchHandoverResponse> handovers = l.getHandovers().stream().map(h -> {
            h.getParts().forEach(p -> Owed.ofPart(p.getAmount(), p.getPaidAmount(), p.getStatus()).ifPresent(owed::add));
            return new LunchHandoverResponse(h.getId(), h.getFromColleague().getId(), h.getFromColleague().getName(),
                    h.getFromColleague().isSelf(), Money.of(h.total()),
                    h.getParts().stream().map(p -> new TakerResponse(p.getColleague().getId(), p.getColleague().getName(),
                            p.getColleague().isSelf(), p.getColleague().isArchived(), p.getAmount(), p.getPaidAmount(),
                            p.getStatus())).toList());
        }).toList();

        BigDecimal total = Money.of(l.getItems().stream().map(LunchItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        return new LunchDetail(l.getId(), l.getLunchDate(), l.getRestaurant().getId(), l.getRestaurant().getName(),
                l.getNote(), total, outstanding(owed), statusOf(owed), participants, handovers);
    }
}
