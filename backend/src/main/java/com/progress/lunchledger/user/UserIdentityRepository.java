package com.progress.lunchledger.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserIdentityRepository extends JpaRepository<UserIdentity, Long> {

    @Query("select i from UserIdentity i join fetch i.user where i.provider = ?1 and i.providerUserId = ?2")
    Optional<UserIdentity> findByProviderAndProviderUserId(String provider, String providerUserId);

    @Query("select i.provider from UserIdentity i where i.user.id = ?1")
    List<String> findProvidersByUserId(Long userId);
}
