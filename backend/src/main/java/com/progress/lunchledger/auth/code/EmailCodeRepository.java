package com.progress.lunchledger.auth.code;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailCodeRepository extends JpaRepository<EmailCode, Long> {

    /** The newest code of this kind sent to {@code email}, locked so two tries can't race. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c from EmailCode c
            where c.email = :email and c.purpose = :purpose
            order by c.createdAt desc, c.id desc
            limit 1
            """)
    Optional<EmailCode> findLatestForUpdate(@Param("email") String email, @Param("purpose") EmailCodePurpose purpose);

    /** The newest code sent to {@code email} for any purpose: the resend wait counts from it. */
    @Query("""
            select max(c.createdAt) from EmailCode c
            where c.email = :email
            """)
    Optional<Instant> lastSentAt(@Param("email") String email);

    @Query("select count(c) from EmailCode c where c.email = :email and c.createdAt > :since")
    long countSentSince(@Param("email") String email, @Param("since") Instant since);

    /** Closes the open codes of this kind for {@code email}, so only the newest one works. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update EmailCode c set c.closedAt = :now
            where c.email = :email and c.purpose = :purpose and c.closedAt is null
            """)
    int closeOpen(@Param("email") String email, @Param("purpose") EmailCodePurpose purpose, @Param("now") Instant now);

    @Modifying
    @Query("delete from EmailCode c where c.createdAt < :before")
    int deleteCreatedBefore(@Param("before") Instant before);
}
