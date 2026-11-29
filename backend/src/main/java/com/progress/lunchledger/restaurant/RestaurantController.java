package com.progress.lunchledger.restaurant;

import com.progress.lunchledger.restaurant.RestaurantDtos.FoodItemRequest;
import com.progress.lunchledger.restaurant.RestaurantDtos.FoodItemResponse;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantDetail;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantRequest;
import com.progress.lunchledger.restaurant.RestaurantDtos.RestaurantSummary;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/restaurants")
@RequiredArgsConstructor
public class RestaurantController {

    private final RestaurantService service;
    private final CurrentUser me;

    @GetMapping
    public List<RestaurantSummary> list() {
        return service.list(me.id());
    }

    @GetMapping("/{id}")
    public RestaurantDetail get(@PathVariable Long id) {
        return service.get(me.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RestaurantDetail create(@Valid @RequestBody RestaurantRequest req) {
        return service.create(me.id(), req);
    }

    @PutMapping("/{id}")
    public RestaurantDetail update(@PathVariable Long id, @Valid @RequestBody RestaurantRequest req) {
        return service.update(me.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        service.remove(me.id(), id);
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public FoodItemResponse addItem(@PathVariable Long id, @Valid @RequestBody FoodItemRequest req) {
        return service.addItem(me.id(), id, req);
    }

    @PutMapping("/{id}/items/{itemId}")
    public FoodItemResponse updateItem(@PathVariable Long id, @PathVariable Long itemId, @Valid @RequestBody FoodItemRequest req) {
        return service.updateItem(me.id(), id, itemId, req);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        service.deleteItem(me.id(), id, itemId);
    }
}
