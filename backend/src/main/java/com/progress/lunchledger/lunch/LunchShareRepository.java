package com.progress.lunchledger.lunch;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface LunchShareRepository extends JpaRepository<LunchShare, Long> {

    /** Oldest first: the order payments are applied in. */
    @Query("""
            select s from LunchShare s join fetch s.lunch l join fetch l.restaurant
            where s.colleague.id = :colleagueId
            order by l.lunchDate asc, l.id asc
            """)
    List<LunchShare> findByColleagueOldestFirst(@Param("colleagueId") Long colleagueId);

    /** [colleagueId, totalOwed, totalCovered, unpaidCount, lastLunchDate] */
    @Query("""
            select s.colleague.id, sum(s.amount), sum(s.paidAmount),
                   sum(case when s.status in (com.progress.lunchledger.ledger.ShareStatus.PENDING,
                                              com.progress.lunchledger.ledger.ShareStatus.PARTIAL) then 1 else 0 end),
                   max(l.lunchDate)
            from LunchShare s join s.lunch l
            where s.colleague.id in :colleagueIds
            group by s.colleague.id
            """)
    List<Object[]> aggregatesByColleague(@Param("colleagueIds") Collection<Long> colleagueIds);

    /** [lunchId, outstanding, unpaidCount, pendingCount, shareCount], over non-self shares only */
    @Query("""
            select s.lunch.id, sum(s.amount - s.paidAmount),
                   sum(case when s.status in (com.progress.lunchledger.ledger.ShareStatus.PENDING,
                                              com.progress.lunchledger.ledger.ShareStatus.PARTIAL) then 1 else 0 end),
                   sum(case when s.status = com.progress.lunchledger.ledger.ShareStatus.PENDING then 1 else 0 end),
                   count(s)
            from LunchShare s
            where s.lunch.id in :lunchIds and s.status <> com.progress.lunchledger.ledger.ShareStatus.SELF
            group by s.lunch.id
            """)
    List<Object[]> outstandingByLunch(@Param("lunchIds") Collection<Long> lunchIds);

    @Query("""
            select count(s) from LunchShare s
            where s.lunch.owner.id = :ownerId
              and s.status in (com.progress.lunchledger.ledger.ShareStatus.PENDING,
                               com.progress.lunchledger.ledger.ShareStatus.PARTIAL)
            """)
    long countUnpaid(@Param("ownerId") Long ownerId);
}
