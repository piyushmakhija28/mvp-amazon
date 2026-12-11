package com.amazon.mvp.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.form.ChangePasswordForm;
import com.amazon.mvp.form.ForgotPasswordForm;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResetPasswordForm;
import com.amazon.mvp.service.PasswordResetDeliveryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Full-stack integration tests for forgot-password, reset-password, and authenticated change-password flows.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Password Recovery Integration Tests")
class PasswordRecoveryIntegrationTest extends IntegrationTestSupport {

    @MockitoSpyBean
    private PasswordResetDeliveryService passwordResetDeliveryService;

    /**
     * Verifies forgot-password does not leak user existence and reset-password rotates credentials and revokes sessions.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should complete forgot-password and reset-password lifecycle and revoke old refresh tokens")
    void shouldCompleteForgotAndResetPasswordFlow() throws Exception {
        String email = uniqueEmail("reset-flow");
        signUpCustomer("Riya Verma", email, DEFAULT_TEST_PASSWORD, "+919876543210");
        AuthTokenDto initialSession = loginAndVerify2fa(email, DEFAULT_TEST_PASSWORD);

        ForgotPasswordForm unknown = new ForgotPasswordForm();
        unknown.setEmail(uniqueEmail("unknown-user"));
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unknown)))
                .andExpect(status().isOk());

        ForgotPasswordForm forgot = new ForgotPasswordForm();
        forgot.setEmail(email);
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgot)))
                .andExpect(status().isOk());

        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(passwordResetDeliveryService, atLeastOnce())
                .sendPasswordResetToken(eq(email), tokenCaptor.capture(), any());
        String rawToken = tokenCaptor.getValue();

        ResetPasswordForm reset = new ResetPasswordForm();
        reset.setToken(rawToken);
        reset.setNewPassword("UpdatedPass@123");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reset)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reset)))
                .andExpect(status().isBadRequest());

        RefreshTokenForm staleRefresh = new RefreshTokenForm();
        staleRefresh.setRefreshToken(initialSession.getRefreshToken());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleRefresh)))
                .andExpect(status().isUnauthorized());

        LoginForm loginWithNewPassword = new LoginForm();
        loginWithNewPassword.setEmail(email);
        loginWithNewPassword.setPassword("UpdatedPass@123");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginWithNewPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.challengeId").isNotEmpty());
    }

    /**
     * Verifies authenticated change-password validates current password, updates hash, and revokes refresh tokens.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should enforce current password and revoke sessions on change-password")
    void shouldChangePasswordWhenAuthenticated() throws Exception {
        String email = uniqueEmail("change-pass");
        signUpCustomer("Kabir Mehta", email, DEFAULT_TEST_PASSWORD, "+919876543210");
        AuthTokenDto session = loginAndVerify2fa(email, DEFAULT_TEST_PASSWORD);

        ChangePasswordForm wrongCurrent = new ChangePasswordForm();
        wrongCurrent.setCurrentPassword("Wrong@123");
        wrongCurrent.setNewPassword("ChangedPass@123");
        mockMvc.perform(post("/api/v1/users/me/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.getAccessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongCurrent)))
                .andExpect(status().isUnauthorized());

        ChangePasswordForm validChange = new ChangePasswordForm();
        validChange.setCurrentPassword(DEFAULT_TEST_PASSWORD);
        validChange.setNewPassword("ChangedPass@123");
        mockMvc.perform(post("/api/v1/users/me/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.getAccessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validChange)))
                .andExpect(status().isOk());

        RefreshTokenForm staleRefresh = new RefreshTokenForm();
        staleRefresh.setRefreshToken(session.getRefreshToken());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleRefresh)))
                .andExpect(status().isUnauthorized());
    }
}
