package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.SupportTicketCategory;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.form.SupportTicketAdminUpdateForm;
import com.amazon.mvp.form.SupportTicketCreateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Full-stack integration tests for customer support tickets and administrative triage lifecycle.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Support Ticket Integration Tests")
class SupportTicketIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    /**
     * Verifies customer ticket creation, cross-customer isolation, admin triage/reply,
     * customer follow-up, resolution, and ticket closure.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should complete full customer-admin support ticket lifecycle with ownership enforcement")
    void shouldCompleteSupportTicketLifecycle() throws Exception {
        String customerToken = signUpAndAuthenticate("ticket-owner");
        String otherCustomerToken = signUpAndAuthenticate("ticket-other");

        mockMvc.perform(get("/api/v1/admin/tickets")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isForbidden());

        SupportTicketCreateForm createForm = new SupportTicketCreateForm();
        createForm.setCategory(SupportTicketCategory.PAYMENT_ISSUE);
        createForm.setPriority(SupportTicketPriority.HIGH);
        createForm.setSubject("Duplicate authorization hold");
        createForm.setMessage("Please confirm the second pending hold will drop.");

        MvcResult createdRes = mockMvc.perform(post("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.messages.length()").value(1))
                .andReturn();

        long ticketId = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        String ticketNumber = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("ticketNumber").asText();

        mockMvc.perform(get("/api/v1/tickets/{ticketId}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherCustomerToken)))
                .andExpect(status().isForbidden());

        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        mockMvc.perform(get("/api/v1/admin/tickets")
                        .param("status", "OPEN")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].ticketNumber", hasItem(ticketNumber)));

        SupportTicketMessageForm adminReply = new SupportTicketMessageForm();
        adminReply.setMessage("Confirmed only one capture succeeded; authorization hold releases automatically.");
        mockMvc.perform(post("/api/v1/admin/tickets/{ticketId}/messages", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminReply)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("WAITING_ON_CUSTOMER"))
                .andExpect(jsonPath("$.data.messages.length()").value(2));

        SupportTicketMessageForm customerReply = new SupportTicketMessageForm();
        customerReply.setMessage("Thank you, I see the hold cleared now.");
        mockMvc.perform(post("/api/v1/tickets/{ticketId}/messages", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customerReply)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.messages.length()").value(3));

        SupportTicketAdminUpdateForm resolveForm = new SupportTicketAdminUpdateForm();
        resolveForm.setStatus(SupportTicketStatus.RESOLVED);
        resolveForm.setResolutionNote("Authorization hold verified released.");
        mockMvc.perform(patch("/api/v1/admin/tickets/{ticketId}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resolveForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionNote").value("Authorization hold verified released."));

        mockMvc.perform(patch("/api/v1/tickets/{ticketId}/close", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/v1/tickets/{ticketId}/messages", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customerReply)))
                .andExpect(status().isBadRequest());
    }
}
