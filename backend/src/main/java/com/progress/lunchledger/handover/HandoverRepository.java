package com.progress.lunchledger.handover;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HandoverRepository extends JpaRepository<Handover, Long> {

    @Query("""
            select distinct h from Handover h join fetch h.fromColleague
            left join fetch h.parts p left join fetch p.colleague
            where h.id = :id and h.owner.id = :ownerId
            """)
    Optional<Handover> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    /** Handovers of this colleague's tab, oldest first, with who took each part. */
    @Query("""
            select distinct h from Handover h left join fetch h.parts p left join fetch p.colleague
            where h.fromColleague.id = :colleagueId
            order by h.handedOn asc, h.id asc
            """)
    List<Handover> findGivenBy(@Param("colleagueId") Long colleagueId);

    @Query("""
            select distinct h from Handover h join fetch h.fromColleague
            left join fetch h.parts p left join fetch p.colleague
            where h.id in :ids
            """)
    List<Handover> findWithParts(@Param("ids") Collection<Long> ids);

    @Query("""
            select coalesce(sum(p.amount), 0) from HandoverPart p
            where p.handover.fromColleague.id = :colleagueId
            """)
    BigDecimal sumGivenBy(@Param("colleagueId") Long colleagueId);

    /** [colleagueId, handedOverTotal] */
    @Query("""
            select h.fromColleague.id, sum(p.amount) from HandoverPart p join p.handover h
            where h.fromColleague.id in :colleagueIds
            group by h.fromColleague.id
            """)
    List<Object[]> sumsGivenBy(@Param("colleagueIds") Collection<Long> colleagueIds);

    /** [colleagueId, handedOverTotal] for handovers dated in the range. */
    @Query("""
            select h.fromColleague.id, sum(p.amount) from HandoverPart p join p.handover h
            where h.owner.id = :ownerId and h.handedOn between :from and :to
            group by h.fromColleague.id
            """)
    List<Object[]> givenInRange(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
