package com.progress.lunchledger.restaurant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FoodItemRepository extends JpaRepository<FoodItem, Long> {

    @Query("select f from FoodItem f where f.id = :id and f.restaurant.id = :restaurantId and f.restaurant.owner.id = :ownerId")
    Optional<FoodItem> findOwned(@Param("id") Long id, @Param("restaurantId") Long restaurantId, @Param("ownerId") Long ownerId);

    @Query("select f from FoodItem f where f.restaurant.id = :restaurantId and f.id in :ids")
    List<FoodItem> findInRestaurant(@Param("restaurantId") Long restaurantId, @Param("ids") Collection<Long> ids);
}
