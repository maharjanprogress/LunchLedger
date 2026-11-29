package com.progress.lunchledger.restaurant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

    @Query("select r from Restaurant r where r.owner.id = :ownerId order by r.archived asc, lower(r.name) asc")
    List<Restaurant> findAllByOwner(@Param("ownerId") Long ownerId);

    @Query("select r from Restaurant r where r.id = :id and r.owner.id = :ownerId")
    Optional<Restaurant> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query("select f.restaurant.id, count(f) from FoodItem f where f.restaurant.owner.id = :ownerId and f.archived = false group by f.restaurant.id")
    List<Object[]> countActiveItemsByRestaurant(@Param("ownerId") Long ownerId);
}
