package com.progress.lunchledger.restaurant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class RestaurantDtos {

    private RestaurantDtos() {
    }

    public record RestaurantRequest(
            @NotBlank(message = "Restaurant name is required") @Size(max = 120) String name,
            @Size(max = 255) String location,
            @Size(max = 40) String phone,
            @Size(max = 1000) String notes,
            Boolean archived,
            /** Optional: menu items to create together with a new restaurant. */
            @Valid List<FoodItemRequest> items) {
    }

    public record FoodItemRequest(
            @NotBlank(message = "Item name is required") @Size(max = 120) String name,
            @NotNull(message = "Price is required") @DecimalMin(value = "0.00", message = "Price can't be negative")
            @Digits(integer = 10, fraction = 2, message = "Price can have at most 2 decimal places") BigDecimal price,
            Boolean archived) {
    }

    public record FoodItemResponse(Long id, String name, BigDecimal price, boolean archived) {
        static FoodItemResponse of(FoodItem f) {
            return new FoodItemResponse(f.getId(), f.getName(), f.getPrice(), f.isArchived());
        }
    }

    public record RestaurantSummary(Long id, String name, String location, String phone, boolean archived,
                                    long itemCount) {
    }

    public record RestaurantDetail(Long id, String name, String location, String phone, String notes,
                                   boolean archived, List<FoodItemResponse> items) {
        static RestaurantDetail of(Restaurant r) {
            return new RestaurantDetail(r.getId(), r.getName(), r.getLocation(), r.getPhone(), r.getNotes(),
                    r.isArchived(), r.getItems().stream().map(FoodItemResponse::of).toList());
        }
    }
}
