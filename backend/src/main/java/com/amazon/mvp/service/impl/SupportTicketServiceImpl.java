package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.SupportTicketDto;
import com.amazon.mvp.dto.SupportTicketMessageDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.SupportTicket;
import com.amazon.mvp.entity.SupportTicketMessage;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.SupportTicketAdminUpdateForm;
import com.amazon.mvp.form.SupportTicketCreateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.SupportTicketMessageRepository;
import com.amazon.mvp.repository.SupportTicketRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.SupportTicketService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation for customer support and order issue ticket workflows.
 */
@Service
@RequiredArgsConstructor
public class SupportTicketServiceImpl implements SupportTicketService {

    private static final int MAX_PAGE_SIZE = 50;

    private final SupportTicketRepository supportTicketRepository;
    private final SupportTicketMessageRepository supportTicketMessageRepository;
    private final OrderRepository orderRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<SupportTicketDto> createTicket(SupportTicketCreateForm form) {
        User customer = SecurityUtils.getCurrentUser();
        Order linkedOrder = null;
        if (form.getOrderId() != null) {
            linkedOrder = orderRepository.findById(form.getOrderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + form.getOrderId()));
            if (!linkedOrder.getUser().getId().equals(customer.getId())) {
                throw new ForbiddenException("You do not have access to this order");
            }
        }

        SupportTicket ticket = SupportTicket.builder()
                .ticketNumber(generateTicketNumber())
                .user(customer)
                .order(linkedOrder)
                .category(form.getCategory())
                .priority(form.getPriority() != null ? form.getPriority() : SupportTicketPriority.MEDIUM)
                .status(SupportTicketStatus.OPEN)
                .subject(form.getSubject().trim())
                .build();
        SupportTicket savedTicket = supportTicketRepository.save(ticket);

        SupportTicketMessage initialMessage = SupportTicketMessage.builder()
                .ticket(savedTicket)
                .sender(customer)
                .senderRole(Role.CUSTOMER)
                .message(form.getMessage().trim())
                .build();
        SupportTicketMessage savedMessage = supportTicketMessageRepository.save(initialMessage);

        return ApiResponseDto.ok(
                toDto(savedTicket, List.of(savedMessage)),
                ServiceMessageConstants.SUPPORT_TICKET_CREATED,
                HttpStatus.CREATED.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<SupportTicketDto>> listMyTickets(int page, int size) {
        User customer = SecurityUtils.getCurrentUser();
        Pageable pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE));
        Page<SupportTicketDto> tickets = supportTicketRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(customer.getId(), pageable)
                .map(ticket -> toDto(ticket, null));
        return ApiResponseDto.ok(
                PageResponseDto.from(tickets),
                ServiceMessageConstants.SUPPORT_TICKETS_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<SupportTicketDto> getMyTicket(Long ticketId) {
        User customer = SecurityUtils.getCurrentUser();
        SupportTicket ticket = findOwnedTicketOrThrow(ticketId, customer.getId());
        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(ticket, messages),
                ServiceMessageConstants.SUPPORT_TICKET_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<SupportTicketDto> replyToMyTicket(Long ticketId, SupportTicketMessageForm form) {
        User customer = SecurityUtils.getCurrentUser();
        SupportTicket ticket = findOwnedTicketOrThrow(ticketId, customer.getId());
        if (ticket.getStatus() == SupportTicketStatus.CLOSED) {
            throw new BadRequestException("Closed support tickets cannot receive new replies");
        }

        SupportTicketMessage reply = SupportTicketMessage.builder()
                .ticket(ticket)
                .sender(customer)
                .senderRole(Role.CUSTOMER)
                .message(form.getMessage().trim())
                .build();
        supportTicketMessageRepository.save(reply);

        if (ticket.getStatus() == SupportTicketStatus.WAITING_ON_CUSTOMER
                || ticket.getStatus() == SupportTicketStatus.RESOLVED) {
            ticket.setStatus(SupportTicketStatus.IN_PROGRESS);
            ticket.setResolvedAt(null);
            supportTicketRepository.save(ticket);
        }

        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(ticket, messages),
                ServiceMessageConstants.SUPPORT_TICKET_REPLIED,
                HttpStatus.CREATED.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<SupportTicketDto> closeMyTicket(Long ticketId) {
        User customer = SecurityUtils.getCurrentUser();
        SupportTicket ticket = findOwnedTicketOrThrow(ticketId, customer.getId());
        if (ticket.getStatus() == SupportTicketStatus.CLOSED) {
            throw new BadRequestException("Support ticket is already closed");
        }
        ticket.setStatus(SupportTicketStatus.CLOSED);
        ticket.setClosedAt(LocalDateTime.now());
        SupportTicket saved = supportTicketRepository.save(ticket);
        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(saved, messages),
                ServiceMessageConstants.SUPPORT_TICKET_CLOSED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<SupportTicketDto>> listAdminTickets(
            SupportTicketStatus status, SupportTicketPriority priority, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE));
        Page<SupportTicket> result;
        if (status != null && priority != null) {
            result = supportTicketRepository.findByStatusAndPriorityOrderByCreatedAtDescIdDesc(
                    status, priority, pageable);
        } else if (status != null) {
            result = supportTicketRepository.findByStatusOrderByCreatedAtDescIdDesc(status, pageable);
        } else if (priority != null) {
            result = supportTicketRepository.findByPriorityOrderByCreatedAtDescIdDesc(priority, pageable);
        } else {
            result = supportTicketRepository.findAllByOrderByCreatedAtDescIdDesc(pageable);
        }
        return ApiResponseDto.ok(
                PageResponseDto.from(result.map(ticket -> toDto(ticket, null))),
                ServiceMessageConstants.SUPPORT_TICKETS_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<SupportTicketDto> getAdminTicket(Long ticketId) {
        SupportTicket ticket = findTicketOrThrow(ticketId);
        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(ticket, messages),
                ServiceMessageConstants.SUPPORT_TICKET_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<SupportTicketDto> replyAsAdmin(Long ticketId, SupportTicketMessageForm form) {
        User admin = SecurityUtils.getCurrentUser();
        SupportTicket ticket = findTicketOrThrow(ticketId);
        if (ticket.getStatus() == SupportTicketStatus.CLOSED) {
            throw new BadRequestException("Closed support tickets cannot receive new replies");
        }

        SupportTicketMessage reply = SupportTicketMessage.builder()
                .ticket(ticket)
                .sender(admin)
                .senderRole(Role.ADMIN)
                .message(form.getMessage().trim())
                .build();
        supportTicketMessageRepository.save(reply);

        if (ticket.getAssignedAdmin() == null) {
            ticket.setAssignedAdmin(admin);
        }
        if (ticket.getStatus() == SupportTicketStatus.OPEN
                || ticket.getStatus() == SupportTicketStatus.IN_PROGRESS) {
            ticket.setStatus(SupportTicketStatus.WAITING_ON_CUSTOMER);
        }
        SupportTicket saved = supportTicketRepository.save(ticket);

        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(saved, messages),
                ServiceMessageConstants.SUPPORT_TICKET_REPLIED,
                HttpStatus.CREATED.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<SupportTicketDto> updateTicketAsAdmin(
            Long ticketId, SupportTicketAdminUpdateForm form) {
        User admin = SecurityUtils.getCurrentUser();
        SupportTicket ticket = findTicketOrThrow(ticketId);

        if (ticket.getAssignedAdmin() == null) {
            ticket.setAssignedAdmin(admin);
        }
        if (form.getPriority() != null) {
            ticket.setPriority(form.getPriority());
        }
        if (form.getResolutionNote() != null) {
            ticket.setResolutionNote(
                    form.getResolutionNote().isBlank() ? null : form.getResolutionNote().trim());
        }
        if (form.getStatus() != null) {
            ticket.setStatus(form.getStatus());
            if (form.getStatus() == SupportTicketStatus.RESOLVED && ticket.getResolvedAt() == null) {
                ticket.setResolvedAt(LocalDateTime.now());
            } else if (form.getStatus() == SupportTicketStatus.CLOSED && ticket.getClosedAt() == null) {
                ticket.setClosedAt(LocalDateTime.now());
            }
        }

        SupportTicket saved = supportTicketRepository.save(ticket);
        List<SupportTicketMessage> messages =
                supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return ApiResponseDto.ok(
                toDto(saved, messages),
                ServiceMessageConstants.SUPPORT_TICKET_UPDATED,
                HttpStatus.OK.value());
    }

    private SupportTicket findTicketOrThrow(Long ticketId) {
        return supportTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));
    }

    private SupportTicket findOwnedTicketOrThrow(Long ticketId, Long userId) {
        SupportTicket ticket = findTicketOrThrow(ticketId);
        if (!ticket.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have access to this support ticket");
        }
        return ticket;
    }

    private String generateTicketNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        int suffix = ThreadLocalRandom.current().nextInt(1_000_000);
        return String.format("TKT-%s-%06d", datePart, suffix);
    }

    private SupportTicketDto toDto(SupportTicket ticket, List<SupportTicketMessage> messages) {
        List<SupportTicketMessageDto> messageDtos = messages == null
                ? null
                : messages.stream().map(this::toMessageDto).toList();
        return SupportTicketDto.builder()
                .id(ticket.getId())
                .ticketNumber(ticket.getTicketNumber())
                .userId(ticket.getUser().getId())
                .customerName(ticket.getUser().getFullName())
                .orderId(ticket.getOrder() != null ? ticket.getOrder().getId() : null)
                .orderNumber(ticket.getOrder() != null ? ticket.getOrder().getOrderNumber() : null)
                .category(ticket.getCategory())
                .priority(ticket.getPriority())
                .status(ticket.getStatus())
                .subject(ticket.getSubject())
                .resolutionNote(ticket.getResolutionNote())
                .assignedAdminName(ticket.getAssignedAdmin() != null ? ticket.getAssignedAdmin().getFullName() : null)
                .resolvedAt(ticket.getResolvedAt())
                .closedAt(ticket.getClosedAt())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .messages(messageDtos)
                .build();
    }

    private SupportTicketMessageDto toMessageDto(SupportTicketMessage message) {
        return SupportTicketMessageDto.builder()
                .id(message.getId())
                .senderUserId(message.getSender().getId())
                .senderName(message.getSender().getFullName())
                .senderRole(message.getSenderRole())
                .message(message.getMessage())
                .createdAt(message.getCreatedAt())
                .build();
    }
}
