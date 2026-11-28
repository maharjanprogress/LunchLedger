package com.progress.lunchledger.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("select p from Payment p join fetch p.colleague where p.id = :id and p.owner.id = :ownerId")
    Optional<Payment> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query("""
            select p from Payment p join fetch p.colleague
            where p.owner.id = :ownerId and p.paidOn between :from and :to
            order by p.paidOn desc, p.id desc
            """)
    List<Payment> findInRange(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select p from Payment p where p.colleague.id = :colleagueId order by p.paidOn asc, p.id asc")
    List<Payment> findByColleague(@Param("colleagueId") Long colleagueId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.colleague.id = :colleagueId")
    BigDecimal sumByColleague(@Param("colleagueId") Long colleagueId);

    /** [colleagueId, totalPaid] */
    @Query("select p.colleague.id, sum(p.amount) from Payment p where p.colleague.id in :colleagueIds group by p.colleague.id")
    List<Object[]> sumsByColleague(@Param("colleagueIds") Collection<Long> colleagueIds);

    /** [date, total] */
    @Query("""
            select p.paidOn, sum(p.amount) from Payment p
            where p.owner.id = :ownerId and p.paidOn between :from and :to
            group by p.paidOn
            """)
    List<Object[]> dailyCollected(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.owner.id = :ownerId")
    BigDecimal totalAllTime(@Param("ownerId") Long ownerId);
}
