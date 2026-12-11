package com.amazon.mvp.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.SupportTicketDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.SupportTicket;
import com.amazon.mvp.entity.SupportTicketMessage;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.enums.SupportTicketCategory;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.form.SupportTicketCreateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.SupportTicketMessageRepository;
import com.amazon.mvp.repository.SupportTicketRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.impl.SupportTicketServiceImpl;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link SupportTicketServiceImpl}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SupportTicketServiceImpl Unit Tests")
class SupportTicketServiceImplUnitTest {

    @Mock
    private SupportTicketRepository supportTicketRepository;

    @Mock
    private SupportTicketMessageRepository supportTicketMessageRepository;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private SupportTicketServiceImpl supportTicketService;

    /**
     * Verifies ticket creation links an owned order and persists the initial customer message.
     */
    @Test
    @DisplayName("should create support ticket with linked order and initial message")
    void shouldCreateTicketWithOwnedOrder() {
        User customer = User.builder().id(5L).fullName("Neha Verma").role(Role.CUSTOMER).build();
        Order order = Order.builder().id(88L).orderNumber("ORD-2026-00088").user(customer).build();

        SupportTicketCreateForm form = new SupportTicketCreateForm();
        form.setOrderId(88L);
        form.setCategory(SupportTicketCategory.DELIVERY_DELAY);
        form.setPriority(SupportTicketPriority.HIGH);
        form.setSubject("Package delayed in transit");
        form.setMessage("Tracking has not moved for 48 hours.");

        when(orderRepository.findById(88L)).thenReturn(Optional.of(order));
        when(supportTicketRepository.save(any(SupportTicket.class))).thenAnswer(inv -> {
            SupportTicket saved = inv.getArgument(0);
            saved.setId(101L);
            return saved;
        });
        when(supportTicketMessageRepository.save(any(SupportTicketMessage.class))).thenAnswer(inv -> {
            SupportTicketMessage saved = inv.getArgument(0);
            saved.setId(201L);
            return saved;
        });

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(customer);

            ApiResponseDto<SupportTicketDto> response = supportTicketService.createTicket(form);

            assertThat(response.getStatus()).isEqualTo(201);
            assertThat(response.getData().getTicketNumber()).startsWith("TKT-");
            assertThat(response.getData().getStatus()).isEqualTo(SupportTicketStatus.OPEN);
            assertThat(response.getData().getPriority()).isEqualTo(SupportTicketPriority.HIGH);
            assertThat(response.getData().getMessages()).hasSize(1);
        }
    }

    /**
     * Verifies opening a ticket against another user's order is forbidden.
     */
    @Test
    @DisplayName("should reject ticket creation for another customer's order")
    void shouldRejectForeignOrderTicket() {
        User customer = User.builder().id(5L).fullName("Neha Verma").role(Role.CUSTOMER).build();
        User otherUser = User.builder().id(9L).fullName("Other User").role(Role.CUSTOMER).build();
        Order foreignOrder = Order.builder().id(88L).orderNumber("ORD-2026-00088").user(otherUser).build();

        SupportTicketCreateForm form = new SupportTicketCreateForm();
        form.setOrderId(88L);
        form.setCategory(SupportTicketCategory.ORDER_ISSUE);
        form.setSubject("Wrong item");
        form.setMessage("Trying to access foreign order.");

        when(orderRepository.findById(88L)).thenReturn(Optional.of(foreignOrder));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(customer);

            assertThatThrownBy(() -> supportTicketService.createTicket(form))
                    .isInstanceOf(ForbiddenException.class);
        }
    }

    /**
     * Verifies customer replies are blocked on closed support tickets.
     */
    @Test
    @DisplayName("should reject reply on closed ticket")
    void shouldRejectReplyOnClosedTicket() {
        User customer = User.builder().id(5L).fullName("Neha Verma").role(Role.CUSTOMER).build();
        SupportTicket closedTicket = SupportTicket.builder()
                .id(101L)
                .ticketNumber("TKT-20261211-000101")
                .user(customer)
                .status(SupportTicketStatus.CLOSED)
                .build();
        SupportTicketMessageForm replyForm = new SupportTicketMessageForm();
        replyForm.setMessage("Following up");

        when(supportTicketRepository.findById(101L)).thenReturn(Optional.of(closedTicket));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(customer);

            assertThatThrownBy(() -> supportTicketService.replyToMyTicket(101L, replyForm))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Closed support tickets");
        }
    }

    /**
     * Verifies administrator reply transitions OPEN ticket to WAITING_ON_CUSTOMER and assigns admin.
     */
    @Test
    @DisplayName("should transition ticket to WAITING_ON_CUSTOMER when admin replies")
    void shouldTransitionTicketWhenAdminReplies() {
        User customer = User.builder().id(5L).fullName("Neha Verma").role(Role.CUSTOMER).build();
        User admin = User.builder().id(1L).fullName("Store Admin").role(Role.ADMIN).build();
        SupportTicket ticket = SupportTicket.builder()
                .id(101L)
                .ticketNumber("TKT-20261211-000101")
                .user(customer)
                .category(SupportTicketCategory.GENERAL)
                .priority(SupportTicketPriority.MEDIUM)
                .status(SupportTicketStatus.OPEN)
                .subject("Invoice query")
                .build();
        SupportTicketMessageForm replyForm = new SupportTicketMessageForm();
        replyForm.setMessage("We have re-issued your GST invoice.");

        when(supportTicketRepository.findById(101L)).thenReturn(Optional.of(ticket));
        when(supportTicketMessageRepository.save(any(SupportTicketMessage.class))).thenAnswer(inv -> inv.getArgument(0));
        when(supportTicketRepository.save(any(SupportTicket.class))).thenAnswer(inv -> inv.getArgument(0));
        when(supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(101L))
                .thenReturn(List.of(SupportTicketMessage.builder()
                        .id(202L)
                        .sender(admin)
                        .senderRole(Role.ADMIN)
                        .message("We have re-issued your GST invoice.")
                        .build()));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(admin);

            ApiResponseDto<SupportTicketDto> response = supportTicketService.replyAsAdmin(101L, replyForm);

            assertThat(response.getStatus()).isEqualTo(201);
            assertThat(response.getData().getStatus()).isEqualTo(SupportTicketStatus.WAITING_ON_CUSTOMER);
            assertThat(response.getData().getAssignedAdminName()).isEqualTo("Store Admin");
            assertThat(response.getData().getMessages()).hasSize(1);
        }
    }
}
