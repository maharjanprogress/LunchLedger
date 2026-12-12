package com.progress.lunchledger.gmail;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

public interface GmailOAuthStateRepository extends JpaRepository<GmailOAuthState, String> {

    @Modifying
    @Transactional
    @Query("delete from GmailOAuthState s where s.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);

    /** Single use: returns 1 only for the one request that consumed it. */
    @Modifying
    @Transactional
    @Query("delete from GmailOAuthState s where s.stateHash = :hash")
    int consume(@Param("hash") String hash);
}
