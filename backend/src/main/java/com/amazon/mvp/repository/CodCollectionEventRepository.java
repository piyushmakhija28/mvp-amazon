package com.amazon.mvp.repository;

import com.amazon.mvp.entity.CodCollectionEvent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads the immutable COD collection audit record for a payment attempt. */
public interface CodCollectionEventRepository extends JpaRepository<CodCollectionEvent, Long> {

    Optional<CodCollectionEvent> findByPaymentTransaction_Id(Long paymentTransactionId);
}
