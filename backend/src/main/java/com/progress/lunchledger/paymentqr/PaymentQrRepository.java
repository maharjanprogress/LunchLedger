package com.progress.lunchledger.paymentqr;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentQrRepository extends JpaRepository<PaymentQrCode, Long> {

    @Query("select q from PaymentQrCode q where q.owner.id = :ownerId order by q.createdAt asc, q.id asc")
    List<PaymentQrCode> findByOwner(@Param("ownerId") Long ownerId);

    @Query("select q from PaymentQrCode q where q.id = :id and q.owner.id = :ownerId")
    Optional<PaymentQrCode> findOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query("select q from PaymentQrCode q join fetch q.owner where q.id = :id")
    Optional<PaymentQrCode> findWithOwner(@Param("id") Long id);

    @Query("select count(q) from PaymentQrCode q where q.owner.id = :ownerId")
    long countByOwner(@Param("ownerId") Long ownerId);
}
