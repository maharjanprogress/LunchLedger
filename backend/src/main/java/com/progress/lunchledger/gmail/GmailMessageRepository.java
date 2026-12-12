package com.progress.lunchledger.gmail;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface GmailMessageRepository extends JpaRepository<GmailMessage, Long> {

    @Query("select m.gmailMessageId from GmailMessage m where m.userId = :userId and m.gmailMessageId in :ids")
    Set<String> findKnownIds(@Param("userId") Long userId, @Param("ids") Collection<String> ids);

    @Query("select count(m) > 0 from GmailMessage m where m.userId = :userId and m.gmailMessageId = :id")
    boolean isKnown(@Param("userId") Long userId, @Param("id") String gmailMessageId);

    @Query("select m from GmailMessage m where m.userId = :userId and m.outcome in :outcomes order by m.receivedAt desc, m.id desc")
    List<GmailMessage> findByOutcome(@Param("userId") Long userId, @Param("outcomes") Collection<MessageOutcome> outcomes, Pageable page);

    @Query("select count(m) from GmailMessage m where m.userId = :userId and m.outcome = com.progress.lunchledger.gmail.MessageOutcome.REVIEW")
    long countReview(@Param("userId") Long userId);

    /** Locks the row so two clicks can't both record a payment from the same review item. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from GmailMessage m where m.id = :id and m.userId = :userId")
    Optional<GmailMessage> lockOwned(@Param("id") Long id, @Param("userId") Long userId);
}
