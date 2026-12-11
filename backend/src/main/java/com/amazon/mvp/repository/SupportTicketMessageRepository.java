package com.amazon.mvp.repository;

import com.amazon.mvp.entity.SupportTicketMessage;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link SupportTicketMessage} entities.
 */
public interface SupportTicketMessageRepository extends JpaRepository<SupportTicketMessage, Long> {

    /**
     * Retrieves all messages for a support ticket in chronological order.
     *
     * @param ticketId support ticket identifier
     * @return ordered list of SupportTicketMessage entities
     */
    @EntityGraph(attributePaths = {"sender"})
    List<SupportTicketMessage> findByTicketIdOrderByCreatedAtAscIdAsc(Long ticketId);
}
