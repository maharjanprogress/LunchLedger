package com.progress.lunchledger.colleague;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ColleagueRepository extends JpaRepository<Colleague, Long> {

    @Query("""
            select c from Colleague c left join fetch c.linkedUser
            where c.owner.id = :ownerId
            order by c.self desc, c.archived asc, lower(c.name) asc
            """)
    List<Colleague> findAllByOwner(@Param("ownerId") Long ownerId);

    @Query("select c from Colleague c left join fetch c.linkedUser where c.id = :id and c.owner.id = :ownerId")
    Optional<Colleague> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query("select c from Colleague c where c.owner.id = :ownerId and c.id in :ids")
    List<Colleague> findOwnedIn(@Param("ownerId") Long ownerId, @Param("ids") Collection<Long> ids);

    @Query("select c from Colleague c where c.owner.id = :ownerId and c.self = true")
    Optional<Colleague> findSelf(@Param("ownerId") Long ownerId);

    @Query("select c from Colleague c where c.owner.id = :ownerId and c.linkedUser.id = :userId")
    Optional<Colleague> findByOwnerAndLinkedUser(@Param("ownerId") Long ownerId, @Param("userId") Long userId);

    /** Entries other users have tagged to {@code userId}: the basis of that user's "My tabs". */
    @Query("""
            select c from Colleague c join fetch c.owner
            where c.linkedUser.id = :userId and c.self = false
            order by lower(c.owner.fullName)
            """)
    List<Colleague> findLinkedTo(@Param("userId") Long userId);

    @Query("select c from Colleague c join fetch c.owner where c.id = :id and c.linkedUser.id = :userId")
    Optional<Colleague> findLinkedToById(@Param("id") Long id, @Param("userId") Long userId);

    /** Used when two users unfriend: remove tags in both directions. */
    @Modifying
    @Query("""
            update Colleague c set c.linkedUser = null
            where (c.owner.id = :a and c.linkedUser.id = :b) or (c.owner.id = :b and c.linkedUser.id = :a)
            """)
    int unlinkBetween(@Param("a") Long a, @Param("b") Long b);
}
