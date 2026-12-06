package com.progress.lunchledger.handover;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface HandoverPartRepository extends JpaRepository<HandoverPart, Long> {

    /** Parts of other tabs this colleague took on, oldest first. */
    @Query("""
            select p from HandoverPart p join fetch p.handover h join fetch h.fromColleague
            where p.colleague.id = :colleagueId
            order by h.handedOn asc, h.id asc
            """)
    List<HandoverPart> findTakenBy(@Param("colleagueId") Long colleagueId);

    /** [lunchId, giverId, takerId, amount, paidAmount, status] of every part handed over on these lunches */
    @Query("""
            select h.lunch.id, h.fromColleague.id, p.colleague.id, p.amount, p.paidAmount, p.status
            from HandoverPart p join p.handover h
            where h.lunch.id in :lunchIds
            """)
    List<Object[]> moneyByLunch(@Param("lunchIds") Collection<Long> lunchIds);

    /** [colleagueId, takenOverTotal, unpaidCount] */
    @Query("""
            select p.colleague.id, sum(p.amount),
                   sum(case when p.status in (com.progress.lunchledger.ledger.ShareStatus.PENDING,
                                              com.progress.lunchledger.ledger.ShareStatus.PARTIAL) then 1 else 0 end)
            from HandoverPart p
            where p.colleague.id in :colleagueIds
            group by p.colleague.id
            """)
    List<Object[]> aggregatesByColleague(@Param("colleagueIds") Collection<Long> colleagueIds);

    @Query("""
            select count(p) from HandoverPart p
            where p.handover.owner.id = :ownerId
              and p.status in (com.progress.lunchledger.ledger.ShareStatus.PENDING,
                               com.progress.lunchledger.ledger.ShareStatus.PARTIAL)
            """)
    long countUnpaid(@Param("ownerId") Long ownerId);

    /** [colleagueId, takenOverTotal] for handovers dated in the range. */
    @Query("""
            select p.colleague.id, sum(p.amount) from HandoverPart p join p.handover h
            where h.owner.id = :ownerId and h.handedOn between :from and :to
            group by p.colleague.id
            """)
    List<Object[]> takenInRange(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [date, amount] of the owner's own food ("Me" shares) others took over on a lunch, by handover date. */
    @Query("""
            select h.handedOn, sum(p.amount) from HandoverPart p join p.handover h join h.fromColleague c
            where h.owner.id = :ownerId and c.self = true and h.handedOn between :from and :to
            group by h.handedOn
            """)
    List<Object[]> selfGivenDaily(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [date, amount] the owner took on themself ("Me" parts), by handover date. */
    @Query("""
            select h.handedOn, sum(p.amount) from HandoverPart p join p.handover h join p.colleague c
            where h.owner.id = :ownerId and c.self = true and h.handedOn between :from and :to
            group by h.handedOn
            """)
    List<Object[]> selfTakenDaily(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
