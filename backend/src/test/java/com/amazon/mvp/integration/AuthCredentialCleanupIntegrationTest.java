package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.security.TokenHash;
import com.amazon.mvp.service.impl.AuthCredentialCleanupService;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** Verifies credential retention cleanup removes only expired challenge/session records. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Authentication credential cleanup integration tests")
class AuthCredentialCleanupIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuthCredentialCleanupService cleanupService;

    @Test
    @DisplayName("should purge expired challenges and old refresh tokens while preserving live credentials")
    void shouldCleanupExpiredCredentialsAndKeepLiveOnes() throws Exception {
        String email = uniqueEmail("auth-cleanup");
        signUpCustomer("Cleanup User", email, DEFAULT_TEST_PASSWORD, null);
        JsonNode firstChallenge = startLogin(email);
        JsonNode firstTokens = verifyChallenge(firstChallenge);
        String expiredChallengeId = firstChallenge.path("challengeId").asText();
        String expiredRefreshHash = TokenHash.sha256(firstTokens.path("refreshToken").asText());

        LocalDateTime old = LocalDateTime.now().minusDays(31);
        jdbcTemplate.update("UPDATE two_factor_challenges SET expires_at = ? WHERE id = ?",
                Timestamp.valueOf(old), expiredChallengeId);
        jdbcTemplate.update("UPDATE refresh_tokens SET expires_at = ?, revoked = TRUE WHERE token_hash = ?",
                Timestamp.valueOf(old), expiredRefreshHash);

        JsonNode liveTokens = verifyChallenge(startLogin(email));
        String liveRefreshHash = TokenHash.sha256(liveTokens.path("refreshToken").asText());
        String liveChallengeId = startLogin(email).path("challengeId").asText();

        int deleted = cleanupService.cleanupExpiredCredentials(LocalDateTime.now());

        assertThat(deleted).isGreaterThanOrEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM two_factor_challenges WHERE id = ?", Integer.class, expiredChallengeId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE token_hash = ?", Integer.class, expiredRefreshHash)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM two_factor_challenges WHERE id = ? AND consumed = FALSE",
                Integer.class, liveChallengeId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE token_hash = ? AND revoked = FALSE",
                Integer.class, liveRefreshHash)).isEqualTo(1);
    }

    private JsonNode startLogin(String email) throws Exception {
        LoginForm form = new LoginForm();
        form.setEmail(email);
        form.setPassword(DEFAULT_TEST_PASSWORD);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private JsonNode verifyChallenge(JsonNode challenge) throws Exception {
        VerifyOtpForm form = new VerifyOtpForm();
        form.setChallengeId(challenge.path("challengeId").asText());
        form.setOtpCode(challenge.path("devOtpHint").asText());
        MvcResult result = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }
}
