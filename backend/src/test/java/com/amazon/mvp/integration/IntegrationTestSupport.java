package com.amazon.mvp.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.ProductRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Abstract base support class providing shared MockMvc helpers and authenticated JWT session setup for integration tests.
 */
public abstract class IntegrationTestSupport {

    protected static final String DEFAULT_TEST_PASSWORD = "Password@123";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected ProductRepository productRepository;

    /**
     * Generates a unique email address for isolated test user registration.
     *
     * @param prefix email local-part prefix
     * @return unique email address
     */
    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.amazonmvp.com";
    }

    /**
     * Registers a new customer account via the signup endpoint.
     *
     * @param fullName customer full name
     * @param email    customer email address
     * @param password raw password
     * @param phone    optional phone number
     * @throws Exception if the MockMvc request fails
     */
    protected void signUpCustomer(String fullName, String email, String password, String phone) throws Exception {
        SignUpForm form = new SignUpForm();
        form.setFullName(fullName);
        form.setEmail(email);
        form.setPassword(password);
        form.setDpdpConsent(true);
        form.setPhone(phone);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated());
    }

    /**
     * Authenticates credentials, verifies the simulated dev 2FA OTP challenge, and returns issued JWT tokens.
     *
     * @param email    registered user email
     * @param password raw user password
     * @return issued AuthTokenDto containing access and refresh tokens
     * @throws Exception if login or 2FA verification fails
     */
    protected AuthTokenDto loginAndVerify2fa(String email, String password) throws Exception {
        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(password);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode loginData = objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("data");
        if (!loginData.path("requires2fa").asBoolean(true)) {
            return objectMapper.treeToValue(loginData.path("tokens"), AuthTokenDto.class);
        }

        VerifyOtpForm otpForm = new VerifyOtpForm();
        otpForm.setChallengeId(loginData.path("challengeId").asText());
        otpForm.setOtpCode(loginData.path("devOtpHint").asText());

        MvcResult verifyResult = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(otpForm)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode tokenData = objectMapper.readTree(verifyResult.getResponse().getContentAsString()).path("data");
        return objectMapper.treeToValue(tokenData, AuthTokenDto.class);
    }

    /**
     * Registers a fresh customer account, completes 2FA verification, and returns the Bearer access token.
     *
     * @param prefix email prefix for the generated test account
     * @return JWT access token string
     * @throws Exception if registration or authentication fails
     */
    protected String signUpAndAuthenticate(String prefix) throws Exception {
        String email = uniqueEmail(prefix);
        signUpCustomer("Test Customer", email, DEFAULT_TEST_PASSWORD, "+919876543210");
        return loginAndVerify2fa(email, DEFAULT_TEST_PASSWORD).getAccessToken();
    }

    /**
     * Formats a raw JWT access token into an HTTP Authorization Bearer header value.
     *
     * @param accessToken JWT access token
     * @return Authorization header value
     */
    protected String bearerToken(String accessToken) {
        return "Bearer " + accessToken;
    }

    /**
     * Queries the seeded catalog and returns the product ID matching the requested SKU.
     *
     * @param sku product SKU to locate
     * @return persisted product ID
     * @throws Exception if the catalog query fails or SKU is not found
     */
    protected Long findSeededProductIdBySku(String sku) throws Exception {
        return productRepository.findBySkuIgnoreCase(sku)
                .map(product -> product.getId())
                .orElseThrow(() -> new IllegalStateException("Seeded product not found for SKU: " + sku));
    }
}
