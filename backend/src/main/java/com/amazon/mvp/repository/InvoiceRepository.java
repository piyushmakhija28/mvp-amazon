package com.amazon.mvp.repository;

import com.amazon.mvp.entity.Invoice;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

/**
 * Spring Data JPA repository for {@link Invoice} tax invoice records.
 */
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /**
     * Finds the invoice associated with a given order identifier.
     *
     * @param orderId order identifier
     * @return optional invoice
     */
    Optional<Invoice> findByOrderId(Long orderId);

    /** Loads the durable invoice and its immutable line snapshots in one query plan. */
    @EntityGraph(attributePaths = "lines")
    Optional<Invoice> findWithLinesByOrderId(Long orderId);
}
