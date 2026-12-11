package com.amazon.mvp.repository;

import com.amazon.mvp.entity.SupportTicket;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link SupportTicket} entities.
 */
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    /**
     * Lists paginated support tickets created by a specific customer.
     *
     * @param userId   customer identifier
     * @param pageable pagination parameters
     * @return page of SupportTicket entities
     */
    @EntityGraph(attributePaths = {"user", "order", "assignedAdmin"})
    Page<SupportTicket> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    /**
     * Lists all paginated support tickets for administrative triage.
     *
     * @param pageable pagination parameters
     * @return page of SupportTicket entities
     */
    @EntityGraph(attributePaths = {"user", "order", "assignedAdmin"})
    Page<SupportTicket> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /**
     * Lists paginated support tickets filtered by status.
     *
     * @param status   ticket status filter
     * @param pageable pagination parameters
     * @return page of SupportTicket entities
     */
    @EntityGraph(attributePaths = {"user", "order", "assignedAdmin"})
    Page<SupportTicket> findByStatusOrderByCreatedAtDescIdDesc(SupportTicketStatus status, Pageable pageable);

    /**
     * Lists paginated support tickets filtered by priority.
     *
     * @param priority ticket priority filter
     * @param pageable pagination parameters
     * @return page of SupportTicket entities
     */
    @EntityGraph(attributePaths = {"user", "order", "assignedAdmin"})
    Page<SupportTicket> findByPriorityOrderByCreatedAtDescIdDesc(SupportTicketPriority priority, Pageable pageable);

    /**
     * Lists paginated support tickets filtered by both status and priority.
     *
     * @param status   ticket status filter
     * @param priority ticket priority filter
     * @param pageable pagination parameters
     * @return page of SupportTicket entities
     */
    @EntityGraph(attributePaths = {"user", "order", "assignedAdmin"})
    Page<SupportTicket> findByStatusAndPriorityOrderByCreatedAtDescIdDesc(
            SupportTicketStatus status, SupportTicketPriority priority, Pageable pageable);
}
