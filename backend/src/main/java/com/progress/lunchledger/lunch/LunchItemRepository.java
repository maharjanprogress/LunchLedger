package com.progress.lunchledger.lunch;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LunchItemRepository extends JpaRepository<LunchItem, Long> {

    /** [lunchId, total, itemCount, participantCount] */
    @Query("""
            select li.lunch.id, sum(li.lineTotal), sum(li.quantity), count(distinct li.colleague.id)
            from LunchItem li where li.lunch.id in :lunchIds group by li.lunch.id
            """)
    List<Object[]> totalsByLunch(@Param("lunchIds") Collection<Long> lunchIds);

    /** [date, total, ownerOwnShare] */
    @Query("""
            select l.lunchDate, sum(li.lineTotal), sum(case when c.self = true then li.lineTotal else 0 end)
            from LunchItem li join li.lunch l join li.colleague c
            where l.owner.id = :ownerId and l.lunchDate between :from and :to
            group by l.lunchDate
            """)
    List<Object[]> dailyTotals(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select coalesce(sum(li.lineTotal), 0) from LunchItem li join li.lunch l
            where l.owner.id = :ownerId and l.lunchDate between :from and :to
            """)
    BigDecimal totalInRange(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select coalesce(sum(li.lineTotal), 0) from LunchItem li where li.lunch.owner.id = :ownerId")
    BigDecimal totalAllTime(@Param("ownerId") Long ownerId);

    /** [colleagueId, name, isSelf, total, lunchCount] */
    @Query("""
            select c.id, c.name, c.self, sum(li.lineTotal), count(distinct l.id)
            from LunchItem li join li.lunch l join li.colleague c
            where l.owner.id = :ownerId and l.lunchDate between :from and :to
            group by c.id, c.name, c.self
            order by sum(li.lineTotal) desc
            """)
    List<Object[]> totalsByColleague(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select li from LunchItem li join fetch li.lunch where li.colleague.id = :colleagueId order by li.id")
    List<LunchItem> findByColleague(@Param("colleagueId") Long colleagueId);
}
