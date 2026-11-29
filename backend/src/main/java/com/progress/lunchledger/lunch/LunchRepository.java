package com.progress.lunchledger.lunch;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LunchRepository extends JpaRepository<Lunch, Long> {

    boolean existsByRestaurantId(Long restaurantId);

    @Query("select l from Lunch l join fetch l.restaurant where l.id = :id and l.owner.id = :ownerId")
    Optional<Lunch> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query("""
            select l from Lunch l join fetch l.restaurant
            where l.owner.id = :ownerId and l.lunchDate between :from and :to
            order by l.lunchDate desc, l.id desc
            """)
    List<Lunch> findInRange(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select l from Lunch l join fetch l.restaurant where l.owner.id = :ownerId order by l.lunchDate desc, l.id desc")
    List<Lunch> findRecent(@Param("ownerId") Long ownerId, Pageable pageable);

    @Query("select l.lunchDate, count(l) from Lunch l where l.owner.id = :ownerId and l.lunchDate between :from and :to group by l.lunchDate")
    List<Object[]> countByDate(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
