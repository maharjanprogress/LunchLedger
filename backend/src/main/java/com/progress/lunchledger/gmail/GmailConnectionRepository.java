package com.progress.lunchledger.gmail;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GmailConnectionRepository extends JpaRepository<GmailConnection, Long> {

    @Query("select c from GmailConnection c left join fetch c.senders where c.user.id = :userId")
    Optional<GmailConnection> findByUserId(@Param("userId") Long userId);

    @Query("select c from GmailConnection c left join fetch c.senders join fetch c.user where c.id = :id")
    Optional<GmailConnection> findWithSenders(@Param("id") Long id);

    @Query("select c.status from GmailConnection c where c.id = :id")
    Optional<GmailStatus> findStatus(@Param("id") Long id);
}
