package com.progress.lunchledger.friend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    @Query("""
            select f from Friendship f
            where (f.requester.id = :a and f.addressee.id = :b) or (f.requester.id = :b and f.addressee.id = :a)
            """)
    Optional<Friendship> findBetween(@Param("a") Long a, @Param("b") Long b);

    @Query("""
            select f from Friendship f join fetch f.requester join fetch f.addressee
            where (f.requester.id = :me or f.addressee.id = :me) and f.status = :status
            order by f.createdAt desc
            """)
    List<Friendship> findForUser(@Param("me") Long me, @Param("status") FriendshipStatus status);

    @Query("""
            select f from Friendship f
            where (f.requester.id = :me and f.addressee.id in :others) or (f.addressee.id = :me and f.requester.id in :others)
            """)
    List<Friendship> findBetweenMany(@Param("me") Long me, @Param("others") Collection<Long> others);

    default boolean areFriends(Long a, Long b) {
        return findBetween(a, b).map(f -> f.getStatus() == FriendshipStatus.ACCEPTED).orElse(false);
    }
}
