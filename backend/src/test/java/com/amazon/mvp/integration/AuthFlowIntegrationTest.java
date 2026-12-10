package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResendOtpForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.form.UserProfileUpdateForm;
import com.amazon.mvp.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tools.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import java.util.stream.Stream;

/**
 * Full-stack integration tests covering customer signup, 2FA OTP verification, JWT authentication, and token refresh.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Auth Flow Integration Tests")
class AuthFlowIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("normalizes signup email independently of the machine default locale")
    void shouldNormalizeEmailUsingLocaleIndependentRules() throws Exception {
        Locale originalLocale = Locale.getDefault();
        String email = "LOGIN-I-" + UUID.randomUUID() + "@test.amazonmvp.com";
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            signUpCustomer("Locale Independent", email, DEFAULT_TEST_PASSWORD, null);
            String persistedEmail = jdbcTemplate.queryForObject(
                    "SELECT email FROM users WHERE email = ?", String.class, email.toLowerCase(Locale.ROOT));
            assertThat(persistedEmail)
                    .isEqualTo(email.toLowerCase(Locale.ROOT));
        } finally {
            Locale.setDefault(originalLocale);
        }
    }

    /**
     * Verifies OTP resend rotates a challenge secret and logout revokes the resulting refresh token.
     *
     * @throws Exception if an authentication request fails
     */
    @Test
    @DisplayName("should resend 2FA OTP, authenticate, logout, and reject refresh-token reuse")
    void shouldResendChallengeAndRevokeRefreshTokenOnLogout() throws Exception {
        String email = uniqueEmail("auth-resend-logout");
        signUpCustomer("Resend Logout User", email, DEFAULT_TEST_PASSWORD, "919811112222");

        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode challenge = objectMapper.readTree(login.getResponse().getContentAsString()).path("data");

        ResendOtpForm resendForm = new ResendOtpForm();
        resendForm.setChallengeId(challenge.path("challengeId").asText());
        MvcResult resent = mockMvc.perform(post("/api/v1/auth/resend-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resendForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.challengeId").value(challenge.path("challengeId").asText()))
                .andReturn();
        JsonNode replacement = objectMapper.readTree(resent.getResponse().getContentAsString()).path("data");
        assertThat(replacement.path("devOtpHint").asText()).isNotEqualTo(challenge.path("devOtpHint").asText());

        VerifyOtpForm obsoleteOtp = new VerifyOtpForm();
        obsoleteOtp.setChallengeId(challenge.path("challengeId").asText());
        obsoleteOtp.setOtpCode(challenge.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(obsoleteOtp)))
                .andExpect(status().isUnauthorized());

        VerifyOtpForm verifyForm = new VerifyOtpForm();
        verifyForm.setChallengeId(replacement.path("challengeId").asText());
        verifyForm.setOtpCode(replacement.path("devOtpHint").asText());
        MvcResult verified = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode issuedTokens = objectMapper.readTree(verified.getResponse().getContentAsString()).path("data");
        String refreshToken = issuedTokens.path("refreshToken").asText();

        RefreshTokenForm tokenForm = new RefreshTokenForm();
        tokenForm.setRefreshToken(refreshToken);
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(issuedTokens.path("accessToken").asText()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tokenForm)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tokenForm)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies the complete happy path: signup, login challenge, 2FA OTP verification, profile fetch, and token refresh.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should complete signup, login, 2FA OTP verify, /me fetch, and token refresh")
    void shouldCompleteFullAuthenticationAndRefreshFlow() throws Exception {
        String email = uniqueEmail("auth-positive");

        SignUpForm signUpForm = new SignUpForm();
        signUpForm.setFullName("Rohan Verma");
        signUpForm.setEmail(email);
        signUpForm.setPassword(DEFAULT_TEST_PASSWORD);
        signUpForm.setDpdpConsent(true);
        signUpForm.setPhone("+919811112222");

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signUpForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.fullName").value("Rohan Verma"));

        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requires2fa").value(true))
                .andExpect(jsonPath("$.data.challengeId", notNullValue()))
                .andExpect(jsonPath("$.data.devOtpHint", notNullValue()))
                .andReturn();

        JsonNode challengeData = objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("data");
        VerifyOtpForm verifyForm = new VerifyOtpForm();
        verifyForm.setChallengeId(challengeData.path("challengeId").asText());
        verifyForm.setOtpCode(challengeData.path("devOtpHint").asText());

        MvcResult verifyResult = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn();

        JsonNode tokenData = objectMapper.readTree(verifyResult.getResponse().getContentAsString()).path("data");
        String accessToken = tokenData.path("accessToken").asText();
        String refreshToken = tokenData.path("refreshToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"));

        UserProfileUpdateForm profileForm = new UserProfileUpdateForm();
        profileForm.setFullName("Rohan Updated");
        profileForm.setPhone("919811112222");
        profileForm.setTwoFactorEnabled(false);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileForm)))
                .andExpect(status().isUnauthorized());
        profileForm.setCurrentPassword("IncorrectCurrentPassword!");
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileForm)))
                .andExpect(status().isUnauthorized());
        profileForm.setCurrentPassword(DEFAULT_TEST_PASSWORD);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Rohan Updated"))
                .andExpect(jsonPath("$.data.phone").value("919811112222"))
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(false));

        UserProfileUpdateForm invalidProfile = new UserProfileUpdateForm();
        invalidProfile.setPhone("not-a-phone");
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidProfile)))
                .andExpect(status().isBadRequest());

        RefreshTokenForm refreshForm = new RefreshTokenForm();
        refreshForm.setRefreshToken(refreshToken);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.refreshToken", notNullValue()));
    }

    @Test
    @DisplayName("should not verify or resend a 2FA challenge after its user account is disabled")
    void shouldReject2faChallengeWhenUserDisabled() throws Exception {
        String email = uniqueEmail("disabled-2fa-challenge");
        signUpCustomer("Disabled Challenge User", email, DEFAULT_TEST_PASSWORD, null);
        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk()).andReturn();
        JsonNode challenge = objectMapper.readTree(login.getResponse().getContentAsString()).path("data");

        var user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        user.setEnabled(false);
        userRepository.saveAndFlush(user);

        VerifyOtpForm verification = new VerifyOtpForm();
        verification.setChallengeId(challenge.path("challengeId").asText());
        verification.setOtpCode(challenge.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verification)))
                .andExpect(status().isUnauthorized());

        ResendOtpForm resend = new ResendOtpForm();
        resend.setChallengeId(challenge.path("challengeId").asText());
        mockMvc.perform(post("/api/v1/auth/resend-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resend)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies duplicate email registration is rejected with HTTP 409 Conflict.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject duplicate email signup with 409 Conflict")
    void shouldRejectDuplicateEmailSignup() throws Exception {
        String email = uniqueEmail("auth-dup");
        signUpCustomer("First User", email, DEFAULT_TEST_PASSWORD, "+919811110001");

        SignUpForm duplicateForm = new SignUpForm();
        duplicateForm.setFullName("Second User");
        duplicateForm.setEmail(email);
        duplicateForm.setPassword(DEFAULT_TEST_PASSWORD);
        duplicateForm.setDpdpConsent(true);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateForm)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409));
    }

    /**
     * Verifies invalid signup payloads fail Bean Validation with HTTP 400 Bad Request.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject invalid signup payload with 400 Bad Request")
    void shouldRejectInvalidSignupPayload() throws Exception {
        SignUpForm invalidForm = new SignUpForm();
        invalidForm.setFullName("");
        invalidForm.setEmail("not-an-email");
        invalidForm.setPassword("short");
        invalidForm.setDpdpConsent(true);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidForm)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("should reject passwords exceeding BCrypt's UTF-8 byte limit and malformed phone numbers")
    void shouldRejectPasswordByteOverflowAndInvalidPhone() throws Exception {
        SignUpForm byteOverflowPassword = new SignUpForm();
        byteOverflowPassword.setFullName("Byte Overflow User");
        byteOverflowPassword.setEmail(uniqueEmail("password-byte-overflow"));
        byteOverflowPassword.setPassword("😀".repeat(19));
        byteOverflowPassword.setPhone("not-a-phone");
        byteOverflowPassword.setDpdpConsent(true);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(byteOverflowPassword)))
                .andExpect(status().isBadRequest());

        SignUpForm invalidPhone = new SignUpForm();
        invalidPhone.setFullName("Invalid Phone User");
        invalidPhone.setEmail(uniqueEmail("invalid-phone"));
        invalidPhone.setPassword(DEFAULT_TEST_PASSWORD);
        invalidPhone.setPhone("letters-only");
        invalidPhone.setDpdpConsent(true);
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPhone)))
                .andExpect(status().isBadRequest());

        String boundaryEmail = uniqueEmail("password-72-byte-boundary");
        signUpCustomer("Password Boundary User", boundaryEmail, "a".repeat(72), "+919811112222");
        assertThat(loginAndVerify2fa(boundaryEmail, "a".repeat(72)).getAccessToken()).isNotBlank();
    }

    @ParameterizedTest(name = "signup validation rejects {0}")
    @MethodSource("invalidSignupBodies")
    @DisplayName("should reject each invalid signup field independently")
    void shouldRejectInvalidSignupFields(String scenario, String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidSignupBodies() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("missing name", """
                        {"email":"valid@example.test","password":"Password1!","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("missing email", """
                        {"fullName":"Valid Name","password":"Password1!","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("missing password", """
                        {"fullName":"Valid Name","email":"valid@example.test","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("one-character name", """
                        {"fullName":"A","email":"valid@example.test","password":"Password1!","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("name longer than 100 characters", """
                        {"fullName":"%s","email":"valid@example.test","password":"Password1!","dpdpConsent":true}
                        """.formatted("N".repeat(101))),
                org.junit.jupiter.params.provider.Arguments.of("malformed email", """
                        {"fullName":"Valid Name","email":"not-an-email","password":"Password1!","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("email longer than 150 characters", """
                        {"fullName":"Valid Name","email":"%s","password":"Password1!","dpdpConsent":true}
                        """.formatted("a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(18) + ".com")),
                org.junit.jupiter.params.provider.Arguments.of("password shorter than eight characters", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"1234567","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("password longer than 72 characters", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"%s","dpdpConsent":true}
                        """.formatted("a".repeat(73))),
                org.junit.jupiter.params.provider.Arguments.of("consent explicitly declined", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"Password1!","dpdpConsent":false}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("consent missing", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"Password1!"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("phone has fewer than seven digits", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"Password1!","phone":"123456","dpdpConsent":true}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("phone has more than 15 digits", """
                        {"fullName":"Valid Name","email":"valid@example.test","password":"Password1!","phone":"%s","dpdpConsent":true}
                        """.formatted("1".repeat(16))));
    }

    @Test
    @DisplayName("should accept signup minimum name, password, and phone boundaries")
    void shouldAcceptSignupLowerBoundaries() throws Exception {
        SignUpForm form = new SignUpForm();
        form.setFullName("Al");
        form.setEmail(uniqueEmail("signup-lower-bounds"));
        form.setPassword("12345678");
        form.setPhone("1234567");
        form.setDpdpConsent(true);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fullName").value("Al"));
    }

    @Test
    @DisplayName("should accept signup maximum name and phone boundaries")
    void shouldAcceptSignupUpperNameAndPhoneBoundaries() throws Exception {
        SignUpForm form = new SignUpForm();
        form.setFullName("N".repeat(100));
        form.setEmail(uniqueEmail("signup-upper-bounds"));
        form.setPassword(DEFAULT_TEST_PASSWORD);
        form.setPhone("1".repeat(15));
        form.setDpdpConsent(true);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fullName").value("N".repeat(100)));
    }

    @Test
    @DisplayName("should accept signup email at the 150-character maximum")
    void shouldAcceptMaximumLengthSignupEmail() throws Exception {
        SignUpForm form = new SignUpForm();
        form.setFullName("Email Boundary");
        String uniqueLocalPart = "u" + UUID.randomUUID().toString().replace("-", "") + "a".repeat(31);
        form.setEmail(uniqueLocalPart + "@" + "b".repeat(63) + "." + "c".repeat(17) + ".com");
        form.setPassword("Password1!");
        form.setDpdpConsent(true);

        assertThat(form.getEmail()).hasSize(150);
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "login validation rejects {0}")
    @MethodSource("invalidLoginBodies")
    @DisplayName("should reject invalid login field boundaries before authentication")
    void shouldRejectInvalidLoginFields(String scenario, String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidLoginBodies() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("missing email", """
                        {"password":"Password1!"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("missing password", """
                        {"email":"valid@example.test"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("blank password", """
                        {"email":"valid@example.test","password":"   "}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("malformed email", """
                        {"email":"bad","password":"Password1!"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("password over 72 characters", """
                        {"email":"valid@example.test","password":"%s"}
                        """.formatted("a".repeat(73))),
                org.junit.jupiter.params.provider.Arguments.of("UTF-8 password over BCrypt byte limit", """
                        {"email":"valid@example.test","password":"%s"}
                        """.formatted("\uD83D\uDE00".repeat(36))));
    }

    @ParameterizedTest(name = "verification validation rejects {0}")
    @MethodSource("invalidOtpBodies")
    @DisplayName("should reject malformed or oversized 2FA challenge fields")
    void shouldRejectInvalidOtpRequestFields(String scenario, String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidOtpBodies() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("missing challenge", """
                        {"otpCode":"123456"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("missing OTP", """
                        {"challengeId":"valid-id"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("blank challenge", """
                        {"challengeId":" ","otpCode":"123456"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("short OTP", """
                        {"challengeId":"valid-id","otpCode":"12345"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("long OTP", """
                        {"challengeId":"valid-id","otpCode":"1234567"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("non-numeric OTP", """
                        {"challengeId":"valid-id","otpCode":"12ab56"}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("oversized challenge ID", """
                        {"challengeId":"%s","otpCode":"123456"}
                        """.formatted("x".repeat(65))));
    }

    @ParameterizedTest(name = "token request validation rejects {0}")
    @MethodSource("invalidTokenBodies")
    @DisplayName("should reject blank or oversized refresh-token payloads for refresh and logout")
    void shouldRejectInvalidRefreshTokenFields(String scenario, String body) throws Exception {
        String authenticatedAccessToken = signUpAndAuthenticate("invalid-logout-token");
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authenticatedAccessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidTokenBodies() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("missing token", "{}"),
                org.junit.jupiter.params.provider.Arguments.of("blank token", """
                        {"refreshToken":"   "}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("token over 512 characters", """
                        {"refreshToken":"%s"}
                        """.formatted("x".repeat(513))));
    }

    @Test
    @DisplayName("should pass refresh-token length validation at the 512-character maximum")
    void shouldAcceptRefreshTokenMaximumLengthForValidation() throws Exception {
        RefreshTokenForm form = new RefreshTokenForm();
        form.setRefreshToken("x".repeat(512));
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "resend validation rejects {0}")
    @MethodSource("invalidResendBodies")
    @DisplayName("should reject blank or oversized resend challenge identifiers")
    void shouldRejectInvalidResendChallengeFields(String scenario, String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/resend-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidResendBodies() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("missing challenge", "{}"),
                org.junit.jupiter.params.provider.Arguments.of("blank challenge", """
                        {"challengeId":" "}
                        """),
                org.junit.jupiter.params.provider.Arguments.of("challenge over 64 characters", """
                        {"challengeId":"%s"}
                        """.formatted("x".repeat(65))));
    }

    @ParameterizedTest(name = "profile update validation rejects {0}")
    @MethodSource("invalidProfileUpdateForms")
    @DisplayName("should reject invalid profile name and phone boundaries")
    void shouldRejectInvalidProfileUpdateFields(String scenario, UserProfileUpdateForm form) throws Exception {
        String token = signUpAndAuthenticate("profile-validation");
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidProfileUpdateForms() {
        UserProfileUpdateForm oneCharacterName = new UserProfileUpdateForm();
        oneCharacterName.setFullName("A");

        UserProfileUpdateForm whitespaceName = new UserProfileUpdateForm();
        whitespaceName.setFullName("  ");

        UserProfileUpdateForm oversizedName = new UserProfileUpdateForm();
        oversizedName.setFullName("N".repeat(101));

        UserProfileUpdateForm invalidPhone = new UserProfileUpdateForm();
        invalidPhone.setPhone("not-a-phone");

        UserProfileUpdateForm oversizedPhone = new UserProfileUpdateForm();
        oversizedPhone.setPhone("1".repeat(21));

        UserProfileUpdateForm shortPhone = new UserProfileUpdateForm();
        shortPhone.setPhone("1".repeat(6));

        UserProfileUpdateForm phoneBeyondPatternLimit = new UserProfileUpdateForm();
        phoneBeyondPatternLimit.setPhone("1".repeat(16));

        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("one-character name", oneCharacterName),
                org.junit.jupiter.params.provider.Arguments.of("whitespace-only name", whitespaceName),
                org.junit.jupiter.params.provider.Arguments.of("name over 100 characters", oversizedName),
                org.junit.jupiter.params.provider.Arguments.of("malformed phone", invalidPhone),
                org.junit.jupiter.params.provider.Arguments.of("phone under seven digits", shortPhone),
                org.junit.jupiter.params.provider.Arguments.of("phone over 15 digits", phoneBeyondPatternLimit),
                org.junit.jupiter.params.provider.Arguments.of("phone over 20 characters", oversizedPhone));
    }

    @Test
    @DisplayName("should accept profile name and phone boundaries and preserve omitted optional fields")
    void shouldAcceptProfileBoundariesAndOptionalFields() throws Exception {
        String token = signUpAndAuthenticate("profile-boundaries");
        String authHeader = bearerToken(token);
        MvcResult before = mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isOk())
                .andReturn();
        String originalName = objectMapper.readTree(before.getResponse().getContentAsString())
                .path("data").path("fullName").asText();

        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value(originalName))
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(true));

        UserProfileUpdateForm lowerBoundaries = new UserProfileUpdateForm();
        lowerBoundaries.setFullName("Al");
        lowerBoundaries.setPhone("1234567");
        lowerBoundaries.setTwoFactorEnabled(true);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowerBoundaries)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Al"))
                .andExpect(jsonPath("$.data.phone").value("1234567"))
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(true));

        UserProfileUpdateForm upperBoundaries = new UserProfileUpdateForm();
        upperBoundaries.setFullName("N".repeat(100));
        upperBoundaries.setPhone("1".repeat(15));
        upperBoundaries.setTwoFactorEnabled(false);
        upperBoundaries.setCurrentPassword(DEFAULT_TEST_PASSWORD);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(upperBoundaries)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("N".repeat(100)))
                .andExpect(jsonPath("$.data.phone").value("1".repeat(15)))
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(false));

        UserProfileUpdateForm omittedOptional = new UserProfileUpdateForm();
        omittedOptional.setFullName("Final Name");
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(omittedOptional)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(false));

        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Explicit Null\",\"twoFactorEnabled\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.twoFactorEnabled").value(false));
    }

    /**
     * Verifies login with an incorrect password is rejected with HTTP 401 Unauthorized.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject login with wrong password with 401 Unauthorized")
    void shouldRejectWrongPasswordLogin() throws Exception {
        String email = uniqueEmail("auth-badpass");
        signUpCustomer("Wrong Pass User", email, DEFAULT_TEST_PASSWORD, null);

        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword("WrongPassword@999");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    /**
     * Verifies submitting an incorrect 2FA OTP code fails with HTTP 401 Unauthorized.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject invalid 2FA OTP code with 401 Unauthorized")
    void shouldRejectInvalidOtpCode() throws Exception {
        String email = uniqueEmail("auth-badotp");
        signUpCustomer("Bad Otp User", email, DEFAULT_TEST_PASSWORD, null);

        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeData = objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("data");
        String validOtp = challengeData.path("devOtpHint").asText();
        String wrongOtp = "000000".equals(validOtp) ? "999999" : "000000";

        VerifyOtpForm verifyForm = new VerifyOtpForm();
        verifyForm.setChallengeId(challengeData.path("challengeId").asText());
        verifyForm.setOtpCode(wrongOtp);

        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    /** Verifies the third failed OTP attempt locks the challenge, including a subsequent correct code. */
    @Test
    @DisplayName("should lock 2FA challenge after three failed OTP attempts")
    void shouldLockChallengeAtOtpAttemptLimit() throws Exception {
        String email = uniqueEmail("auth-otp-lockout");
        signUpCustomer("OTP Lockout User", email, DEFAULT_TEST_PASSWORD, null);
        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode challenge = objectMapper.readTree(login.getResponse().getContentAsString()).path("data");
        String validOtp = challenge.path("devOtpHint").asText();
        String invalidOtp = "000000".equals(validOtp) ? "999999" : "000000";
        VerifyOtpForm verifyForm = new VerifyOtpForm();
        verifyForm.setChallengeId(challenge.path("challengeId").asText());
        verifyForm.setOtpCode(invalidOtp);

        for (int attempt = 1; attempt <= 3; attempt++) {
            mockMvc.perform(post("/api/v1/auth/verify-2fa")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(verifyForm)))
                    .andExpect(status().isUnauthorized());
        }
        verifyForm.setOtpCode(validOtp);
        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isUnauthorized());
    }

    /** Verifies only three OTP resends are accepted for one challenge. */
    @Test
    @DisplayName("should reject fourth 2FA OTP resend")
    void shouldEnforceOtpResendLimit() throws Exception {
        String email = uniqueEmail("auth-otp-resend-limit");
        signUpCustomer("OTP Resend Limit User", email, DEFAULT_TEST_PASSWORD, null);
        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();
        ResendOtpForm resendForm = new ResendOtpForm();
        resendForm.setChallengeId(objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("challengeId").asText());

        for (int resend = 1; resend <= 3; resend++) {
            mockMvc.perform(post("/api/v1/auth/resend-2fa")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(resendForm)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/auth/resend-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resendForm)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies replaying an already-consumed 2FA OTP challenge fails with HTTP 401 Unauthorized.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject replay of already consumed 2FA OTP with 401 Unauthorized")
    void shouldRejectReplayedConsumedOtp() throws Exception {
        String email = uniqueEmail("auth-replay");
        signUpCustomer("Replay User", email, DEFAULT_TEST_PASSWORD, null);

        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(DEFAULT_TEST_PASSWORD);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeData = objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("data");
        VerifyOtpForm verifyForm = new VerifyOtpForm();
        verifyForm.setChallengeId(challengeData.path("challengeId").asText());
        verifyForm.setOtpCode(challengeData.path("devOtpHint").asText());

        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    /**
     * Verifies accessing /api/v1/auth/me without a Bearer token is rejected with HTTP 401 Unauthorized.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject unauthenticated /me request with 401 Unauthorized")
    void shouldRejectUnauthenticatedCurrentUserRequest() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    /** Verifies a valid token with a modified signature cannot access protected account data. */
    @Test
    @DisplayName("should reject a tampered JWT signature")
    void shouldRejectTamperedJwt() throws Exception {
        String token = signUpAndAuthenticate("auth-tampered-jwt");
        String[] jwtParts = token.split("\\.");
        jwtParts[2] = (jwtParts[2].startsWith("A") ? "B" : "A") + jwtParts[2].substring(1);
        String tampered = String.join(".", jwtParts);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(tampered)))
                .andExpect(status().isUnauthorized());
    }

    /** Verifies a correctly signed JWT whose expiration is in the past cannot authenticate. */
    @Test
    @DisplayName("should reject an expired signed JWT")
    void shouldRejectExpiredJwt() throws Exception {
        byte[] secret = "amazon-mvp-local-development-only-signing-key-2026".getBytes(StandardCharsets.UTF_8);
        Date issuedAt = new Date(System.currentTimeMillis() - 120_000);
        Date expiredAt = new Date(System.currentTimeMillis() - 60_000);
        String expiredToken = Jwts.builder()
                .subject("expired-token@example.test")
                .issuedAt(issuedAt)
                .expiration(expiredAt)
                .signWith(Keys.hmacShaKeyFor(secret))
                .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(expiredToken)))
                .andExpect(status().isUnauthorized());
    }
}
