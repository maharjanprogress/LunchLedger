package com.progress.lunchledger.lunch;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.LunchDtos.LineResponse;
import com.progress.lunchledger.lunch.LunchDtos.LunchDetail;
import com.progress.lunchledger.lunch.LunchDtos.LunchLineRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchStatus;
import com.progress.lunchledger.lunch.LunchDtos.LunchSummary;
import com.progress.lunchledger.lunch.LunchDtos.ParticipantResponse;
import com.progress.lunchledger.restaurant.FoodItem;
import com.progress.lunchledger.restaurant.FoodItemRepository;
import com.progress.lunchledger.restaurant.Restaurant;
import com.progress.lunchledger.restaurant.RestaurantRepository;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private final LedgerService ledger;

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
        return detail(lunch);
    }

    @Transactional
    public LunchDetail update(Long ownerId, Long id, LunchRequest req) {
        Lunch lunch = owned(ownerId, id);
        Set<Long> affected = apply(ownerId, lunch, req);
        lunches.flush();
        ledger.reallocate(affected);
        return detail(lunch);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Lunch lunch = owned(ownerId, id);
        Set<Long> affected = lunch.getShares().stream().map(s -> s.getColleague().getId()).collect(Collectors.toSet());
        lunches.delete(lunch);
        lunches.flush();
        ledger.reallocate(affected);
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

        Set<Long> affected = new HashSet<>(existingColleagues);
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
        return affected;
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
        Map<Long, Object[]> owed = lunchShares.outstandingByLunch(ids).stream().collect(Collectors.toMap(r -> (Long) r[0], r -> r));
        return list.stream().map(l -> {
            Object[] t = totals.get(l.getId());
            Object[] o = owed.get(l.getId());
            BigDecimal total = t == null ? Money.ZERO : Money.of((BigDecimal) t[1]);
            BigDecimal outstanding = o == null ? Money.ZERO : Money.of((BigDecimal) o[1]);
            LunchStatus status = o == null ? LunchStatus.SETTLED
                    : summaryStatus(((Number) o[2]).longValue(), ((Number) o[3]).longValue(), ((Number) o[4]).longValue());
            return new LunchSummary(l.getId(), l.getLunchDate(), l.getRestaurant().getId(), l.getRestaurant().getName(),
                    l.getNote(), total, outstanding,
                    t == null ? 0 : ((Number) t[2]).longValue(), t == null ? 0 : ((Number) t[3]).longValue(), status);
        }).toList();
    }

    /** Status over the non-self shares of a lunch. */
    static LunchStatus summaryStatus(long unpaid, long pending, long shareCount) {
        if (shareCount == 0 || unpaid == 0) {
            return LunchStatus.SETTLED;
        }
        return pending == shareCount ? LunchStatus.PENDING : LunchStatus.PARTIAL;
    }

    private LunchDetail detail(Lunch l) {
        Map<Long, LunchShare> shareBy = l.getShares().stream()
                .collect(Collectors.toMap(s -> s.getColleague().getId(), Function.identity()));
        Map<Long, List<LunchItem>> linesBy = l.getItems().stream()
                .collect(Collectors.groupingBy(i -> i.getColleague().getId(), LinkedHashMap::new, Collectors.toList()));

        List<ParticipantResponse> participants = linesBy.entrySet().stream().map(e -> {
            Colleague c = e.getValue().getFirst().getColleague();
            LunchShare s = shareBy.get(e.getKey());
            return new ParticipantResponse(c.getId(), c.getName(), c.isSelf(), c.isArchived(),
                    s.getAmount(), s.getPaidAmount(), s.getStatus(),
                    e.getValue().stream().map(i -> new LineResponse(i.getId(),
                            i.getFoodItem() == null ? null : i.getFoodItem().getId(),
                            i.getItemName(), i.getUnitPrice(), i.getQuantity(), i.getLineTotal())).toList());
        }).sorted(Comparator.comparing(ParticipantResponse::self).reversed()
                .thenComparing(p -> p.name().toLowerCase())).toList();

        BigDecimal total = Money.of(l.getItems().stream().map(LunchItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal outstanding = Money.of(l.getShares().stream().filter(s -> s.getStatus() != ShareStatus.SELF)
                .map(s -> s.getAmount().subtract(s.getPaidAmount())).reduce(BigDecimal.ZERO, BigDecimal::add));
        return new LunchDetail(l.getId(), l.getLunchDate(), l.getRestaurant().getId(), l.getRestaurant().getName(),
                l.getNote(), total, outstanding, statusOf(l.getShares()), participants);
    }

    static LunchStatus statusOf(List<LunchShare> shares) {
        List<LunchShare> others = shares.stream().filter(s -> s.getStatus() != ShareStatus.SELF).toList();
        if (others.stream().allMatch(s -> s.getStatus() == ShareStatus.PAID)) {
            return LunchStatus.SETTLED;
        }
        if (others.stream().allMatch(s -> s.getStatus() == ShareStatus.PENDING)) {
            return LunchStatus.PENDING;
        }
        return LunchStatus.PARTIAL;
    }
}
