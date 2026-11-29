package com.progress.lunchledger.restaurant;

import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.lunch.LunchRepository;
import com.progress.lunchledger.restaurant.RestaurantDtos.FoodItemRequest;
import com.progress.lunchledger.restaurant.RestaurantDtos.FoodItemResponse;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantDetail;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantRequest;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantSummary;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RestaurantService {

    private final RestaurantRepository restaurants;
    private final FoodItemRepository foodItems;
    private final LunchRepository lunches;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<RestaurantSummary> list(Long ownerId) {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : restaurants.countActiveItemsByRestaurant(ownerId)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return restaurants.findAllByOwner(ownerId).stream()
                .map(r -> new RestaurantSummary(r.getId(), r.getName(), r.getLocation(), r.getPhone(), r.isArchived(),
                        counts.getOrDefault(r.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public RestaurantDetail get(Long ownerId, Long id) {
        return RestaurantDetail.of(owned(ownerId, id));
    }

    @Transactional
    public RestaurantDetail create(Long ownerId, RestaurantRequest req) {
        Restaurant r = new Restaurant();
        r.setOwner(users.getReferenceById(ownerId));
        apply(r, req);
        if (req.items() != null) {
            req.items().forEach(i -> r.getItems().add(newItem(r, i)));
        }
        restaurants.save(r);
        return RestaurantDetail.of(r);
    }

    @Transactional
    public RestaurantDetail update(Long ownerId, Long id, RestaurantRequest req) {
        Restaurant r = owned(ownerId, id);
        apply(r, req);
        return RestaurantDetail.of(r);
    }

    /** Restaurants with lunch history are archived; unused ones are deleted outright. */
    @Transactional
    public void remove(Long ownerId, Long id) {
        Restaurant r = owned(ownerId, id);
        if (lunches.existsByRestaurantId(r.getId())) {
            r.setArchived(true);
        } else {
            restaurants.delete(r);
        }
    }

    @Transactional
    public FoodItemResponse addItem(Long ownerId, Long restaurantId, FoodItemRequest req) {
        Restaurant r = owned(ownerId, restaurantId);
        FoodItem f = newItem(r, req);
        r.getItems().add(f);
        foodItems.save(f);
        return FoodItemResponse.of(f);
    }

    @Transactional
    public FoodItemResponse updateItem(Long ownerId, Long restaurantId, Long itemId, FoodItemRequest req) {
        FoodItem f = foodItems.findOwned(itemId, restaurantId, ownerId).orElseThrow(() -> ApiException.notFound("Menu item"));
        f.setName(req.name().trim());
        f.setPrice(Money.of(req.price()));
        if (req.archived() != null) {
            f.setArchived(req.archived());
        }
        return FoodItemResponse.of(f);
    }

    /** Past lunches keep their own copy of the name and price, so deleting is always safe. */
    @Transactional
    public void deleteItem(Long ownerId, Long restaurantId, Long itemId) {
        FoodItem f = foodItems.findOwned(itemId, restaurantId, ownerId).orElseThrow(() -> ApiException.notFound("Menu item"));
        f.getRestaurant().getItems().remove(f);
    }

    Restaurant owned(Long ownerId, Long id) {
        return restaurants.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("Restaurant"));
    }

    private static void apply(Restaurant r, RestaurantRequest req) {
        r.setName(req.name().trim());
        r.setLocation(blankToNull(req.location()));
        r.setPhone(blankToNull(req.phone()));
        r.setNotes(blankToNull(req.notes()));
        if (req.archived() != null) {
            r.setArchived(req.archived());
        }
    }

    private static FoodItem newItem(Restaurant r, FoodItemRequest req) {
        FoodItem f = new FoodItem();
        f.setRestaurant(r);
        f.setName(req.name().trim());
        f.setPrice(Money.of(req.price()));
        f.setArchived(Boolean.TRUE.equals(req.archived()));
        return f;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
