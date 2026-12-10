package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.entity.TwoFactorChallenge;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import com.amazon.mvp.repository.OtpDeliveryOutboxRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.service.OtpDeliveryRequest;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.impl.OtpDeliveryOutboxProcessor;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Exercises production-only configuration and its externally observable security behavior.
 */
@SpringBootTest(properties = {
    // Isolate production fixture assertions from dev-profile seeding in the full suite.
    // Set SPRING_PROD_TEST_DATASOURCE_* when running this profile-specific test on PostgreSQL.
    "spring.datasource.url=${SPRING_PROD_TEST_DATASOURCE_URL:jdbc:h2:mem:production-profile;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE}",
    "spring.datasource.driver-class-name=${SPRING_PROD_TEST_DATASOURCE_DRIVER_CLASS_NAME:org.h2.Driver}",
    "spring.datasource.username=${SPRING_PROD_TEST_DATASOURCE_USERNAME:sa}",
    "spring.datasource.password=${SPRING_PROD_TEST_DATASOURCE_PASSWORD:}",
    "spring.mail.host=localhost",
    "spring.mail.username=integration",
    "spring.mail.password=integration",
    "app.notifications.email.from=no-reply@example.test",
    "app.bootstrap-admin.email=bootstrap-admin@example.test",
    "app.bootstrap-admin.password=Bootstrap#Admin2026Safe",
    "app.jwt.secret=production-profile-integration-test-secret-12345678901234567890",
    "app.cors.allowed-origins=https://shop.example.test",
    "app.invoice.seller-name=Integration Seller",
    "app.invoice.gstin=29AABCA1234F1Z5",
    "app.invoice.seller-address=Integration Seller Address",
    "app.otp.outbox.encryption-key=production-profile-otp-outbox-test-key-1234567890",
    "app.notifications.email.outbox.poll-interval-ms=86400000"
})
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@DisplayName("Production Profile Integration Tests")
class ProductionProfileIntegrationTest {

    @Autowired
    private Environment environment;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private TwoFactorChallengeRepository challengeRepository;

    @Autowired
    private OtpDeliveryOutboxRepository outboxRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OtpDeliveryService otpDeliveryService;

    @Autowired
    private OtpDeliveryOutboxProcessor outboxProcessor;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void isolateOutboxAndMailStub() {
        reset(mailSender);
        outboxRepository.deleteAllInBatch();
    }

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("should load production hardening settings and enforce the configured CORS allowlist")
    void shouldLoadProductionHardeningAndCors() throws Exception {
        assertThat(environment.getProperty("app.security.rate-limit.enabled", Boolean.class)).isTrue();
        assertThat(environment.getProperty("server.forward-headers-strategy")).isEqualTo("none");
        assertThat(environment.getProperty("app.auth.expose-dev-otp", Boolean.class)).isFalse();
        assertThat(environment.getProperty("spring.h2.console.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("spring.flyway.baseline-on-migrate", Boolean.class)).isFalse();
        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("spring.mail.properties.mail.smtp.starttls.required", Boolean.class)).isTrue();
        assertThat(environment.getProperty("app.otp.outbox.encryption-key"))
                .isNotBlank()
                .isNotEqualTo(environment.getProperty("app.jwt.secret"));

        mockMvc.perform(options("/api/v1/cart")
                        .header("Origin", "https://shop.example.test")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://shop.example.test"));

        mockMvc.perform(options("/api/v1/cart")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("should enforce the production login rate limit and return retry guidance")
    void shouldEnforceProductionRateLimit() throws Exception {
        for (int attempt = 0; attempt < 30; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .header("X-Forwarded-For", "198.51.100.44")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Forwarded-For", "198.51.100.44")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }

    @Test
    @DisplayName("should expose anonymous liveness and readiness health probes without details")
    void shouldExposeAnonymousHealthProbes() throws Exception {
        for (String path : new String[] {
                "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components").doesNotExist());
        }
    }

    @Test
    @DisplayName("should restrict production metrics to administrators and expose operational queue gauges")
    void shouldProtectOperationalMetricsAndExposeOutboxBacklog() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/metrics").with(user("shopper").roles("CUSTOMER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/actuator/metrics").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names", hasItem("app.otp.outbox.records")))
                .andExpect(jsonPath("$.names", hasItem("app.otp.outbox.oldest_pending_age_seconds")))
                .andExpect(jsonPath("$.names", hasItem("app.razorpay.refunds.awaiting_provider_submission")))
                .andExpect(jsonPath("$.names", hasItem("app.razorpay.refunds.oldest_pending_age_seconds")))
                .andExpect(jsonPath("$.names", hasItem("app.payment.reconciliation_required")));

        mockMvc.perform(get("/actuator/metrics/app.otp.outbox.records")
                        .with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableTags[0].tag").value("status"));

        mockMvc.perform(get("/actuator/metrics/app.otp.outbox.records?tag=status:pending")
                        .with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[0].value").isNumber());

        mockMvc.perform(get("/actuator/metrics/app.otp.outbox.oldest_pending_age_seconds")
                        .with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[0].value").isNumber());

        mockMvc.perform(get("/actuator/metrics/app.razorpay.refunds.awaiting_provider_submission")
                        .with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[0].value").isNumber());

        mockMvc.perform(get("/actuator/metrics/app.razorpay.refunds.oldest_pending_age_seconds")
                        .with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[0].value").isNumber());
    }

    @Test
    @DisplayName("should disable seeded demo accounts and provision an enabled administrator in production")
    void shouldDisableDemoAccountsAndBootstrapProductionAdmin() {
        assertThat(userRepository.findByEmailIgnoreCase("admin@amazonmvp.com").orElseThrow().isEnabled()).isFalse();
        assertThat(userRepository.findByEmailIgnoreCase("buyer@amazonmvp.com").orElseThrow().isEnabled()).isFalse();
        assertThat(productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().isActive()).isFalse();
        var bootstrapAdmin = userRepository.findByEmailIgnoreCase("bootstrap-admin@example.test").orElseThrow();
        assertThat(bootstrapAdmin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(bootstrapAdmin.isEnabled()).isTrue();
        assertThat(bootstrapAdmin.isTwoFactorEnabled()).isTrue();
        assertThat(bootstrapAdmin.getPasswordHash()).isNotEqualTo("Bootstrap#Admin2026Safe");
    }

    @Test
    @DisplayName("should persist only encrypted OTP and deliver it from the production outbox")
    void shouldQueueEncryptedOtpAndDeliverIt() {
        String email = "outbox-" + UUID.randomUUID() + "@example.test";
        User user = userRepository.save(User.builder()
                .fullName("Outbox Test")
                .email(email)
                .passwordHash("$2a$12$test-password-hash")
                .build());
        String challengeId = UUID.randomUUID().toString();
        String rawCode = "314159";
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(5);
        String hash = new BCryptPasswordEncoder(4).encode(rawCode);
        challengeRepository.save(TwoFactorChallenge.builder()
                .id(challengeId)
                .user(user)
                .otpHash(hash)
                .expiresAt(expiry)
                .build());

        otpDeliveryService.send(new OtpDeliveryRequest(
                email, "sign in", rawCode, 300, OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, challengeId, hash));

        OtpDeliveryOutbox queued = outboxRepository.findAll().stream()
                .filter(row -> challengeId.equals(row.getReferenceId()))
                .findFirst().orElseThrow();
        assertThat(queued.getStatus()).isEqualTo(OtpDeliveryStatus.PENDING);
        assertThat(queued.getEncryptionKeyId()).isEqualTo("legacy");
        assertThat(queued.getEncryptedCode()).doesNotContain(rawCode);
        assertThat(queued.getEncryptedCode()).isNotEqualTo(rawCode);

        outboxProcessor.processPending();

        OtpDeliveryOutbox delivered = outboxRepository.findById(queued.getId()).orElseThrow();
        assertThat(delivered.getStatus()).isEqualTo(OtpDeliveryStatus.DELIVERED);
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        org.mockito.BDDMockito.then(mailSender).should().send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly(email);
        assertThat(message.getValue().getText()).contains(rawCode);
    }

    @Test
    @DisplayName("should expire a queued OTP when its challenge has already been consumed")
    void shouldSuppressDeliveryForConsumedChallenge() {
        QueuedOtp queued = queueOtp("stale-outbox");
        TwoFactorChallenge challenge = challengeRepository.findById(queued.challengeId()).orElseThrow();
        challenge.setConsumed(true);
        challengeRepository.saveAndFlush(challenge);

        outboxProcessor.processPending();

        OtpDeliveryOutbox expired = outboxRepository.findById(queued.outboxId()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo(OtpDeliveryStatus.EXPIRED);
        assertThat(expired.getEncryptedCode()).doesNotContain(queued.rawCode());
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("should expire a queued OTP after its delivery TTL without contacting SMTP")
    void shouldExpireOutboxPastItsTtl() {
        QueuedOtp queued = queueOtp("expired-outbox");
        OtpDeliveryOutbox row = outboxRepository.findById(queued.outboxId()).orElseThrow();
        row.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        outboxRepository.saveAndFlush(row);

        outboxProcessor.processPending();

        assertThat(outboxRepository.findById(queued.outboxId()).orElseThrow().getStatus())
                .isEqualTo(OtpDeliveryStatus.EXPIRED);
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("should retry a transient SMTP failure after the due time and deliver the same encrypted job")
    void shouldRetryTransientSmtpFailure() {
        QueuedOtp queued = queueOtp("retry-outbox");
        willThrow(new MailSendException("temporary relay failure"))
                .given(mailSender).send(any(SimpleMailMessage.class));

        outboxProcessor.processPending();

        OtpDeliveryOutbox retry = outboxRepository.findById(queued.outboxId()).orElseThrow();
        assertThat(retry.getStatus()).isEqualTo(OtpDeliveryStatus.PENDING);
        assertThat(retry.getAttemptCount()).isEqualTo(1);
        assertThat(retry.getNextAttemptAt()).isAfter(LocalDateTime.now());
        assertThat(retry.getEncryptedCode()).doesNotContain(queued.rawCode());

        reset(mailSender);
        retry.setNextAttemptAt(LocalDateTime.now().minusSeconds(1));
        outboxRepository.saveAndFlush(retry);
        outboxProcessor.processPending();

        OtpDeliveryOutbox delivered = outboxRepository.findById(queued.outboxId()).orElseThrow();
        assertThat(delivered.getStatus()).isEqualTo(OtpDeliveryStatus.DELIVERED);
        assertThat(delivered.getAttemptCount()).isEqualTo(1);
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        org.mockito.BDDMockito.then(mailSender).should().send(message.capture());
        assertThat(message.getValue().getText()).contains(queued.rawCode());
    }

    @Test
    @DisplayName("should reclaim an expired processing lease and complete delivery once")
    void shouldReclaimExpiredLease() {
        QueuedOtp queued = queueOtp("lease-outbox");
        OtpDeliveryOutbox row = outboxRepository.findById(queued.outboxId()).orElseThrow();
        row.setStatus(OtpDeliveryStatus.PROCESSING);
        row.setLeaseUntil(LocalDateTime.now().minusSeconds(1));
        outboxRepository.saveAndFlush(row);

        outboxProcessor.processPending();

        OtpDeliveryOutbox delivered = outboxRepository.findById(queued.outboxId()).orElseThrow();
        assertThat(delivered.getStatus()).isEqualTo(OtpDeliveryStatus.DELIVERED);
        assertThat(delivered.getAttemptCount()).isZero();
        org.mockito.BDDMockito.then(mailSender).should().send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("should clean terminal rows after the configured retention window")
    void shouldCleanupOldTerminalRows() {
        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        OtpDeliveryOutbox terminal = new OtpDeliveryOutbox(
                id, "cleanup@example.test", "sign in", "opaque-encrypted-payload",
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, "expired-challenge", "hash",
                now.plusMinutes(5), now);
        terminal.setStatus(OtpDeliveryStatus.FAILED);
        outboxRepository.saveAndFlush(terminal);
        jdbcTemplate.update("UPDATE otp_delivery_outbox SET updated_at = ? WHERE id = ?",
                now.minusDays(8), id);

        outboxProcessor.processPending();

        assertThat(outboxRepository.existsById(id)).isFalse();
    }

    @Test
    @DisplayName("should roll back a challenge and its outbox row together")
    void shouldKeepChallengeAndOutboxAtomic() {
        User user = userRepository.save(User.builder()
                .fullName("Atomic Outbox Test")
                .email("atomic-outbox-" + UUID.randomUUID() + "@example.test")
                .passwordHash("$2a$12$test-password-hash")
                .build());
        String challengeId = UUID.randomUUID().toString();
        String code = "271828";
        String hash = new BCryptPasswordEncoder(4).encode(code);
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(5);
        TwoFactorChallenge challenge = TwoFactorChallenge.builder()
                .id(challengeId).user(user).otpHash(hash).expiresAt(expiry).build();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(transaction -> {
                    challengeRepository.save(challenge);
                    otpDeliveryService.send(new OtpDeliveryRequest(
                            user.getEmail(), "sign in", code, 300,
                            OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, challengeId, hash));
                    throw new IllegalStateException("force transaction rollback");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("force transaction rollback");

        assertThat(challengeRepository.existsById(challengeId)).isFalse();
        assertThat(outboxRepository.findAll().stream().noneMatch(row -> challengeId.equals(row.getReferenceId()))).isTrue();
    }

    private QueuedOtp queueOtp(String prefix) {
        String email = prefix + "-" + UUID.randomUUID() + "@example.test";
        User user = userRepository.save(User.builder()
                .fullName("Outbox Worker Test")
                .email(email)
                .passwordHash("$2a$12$test-password-hash")
                .build());
        String challengeId = UUID.randomUUID().toString();
        String rawCode = "482731";
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(5);
        String hash = new BCryptPasswordEncoder(4).encode(rawCode);
        challengeRepository.saveAndFlush(TwoFactorChallenge.builder()
                .id(challengeId)
                .user(user)
                .otpHash(hash)
                .expiresAt(expiry)
                .build());
        otpDeliveryService.send(new OtpDeliveryRequest(
                email, "sign in", rawCode, 300,
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, challengeId, hash));
        OtpDeliveryOutbox row = outboxRepository.findAll().stream()
                .filter(item -> challengeId.equals(item.getReferenceId()))
                .findFirst().orElseThrow();
        assertThat(row.getEncryptedCode()).doesNotContain(rawCode);
        return new QueuedOtp(row.getId(), challengeId, rawCode);
    }

    private record QueuedOtp(String outboxId, String challengeId, String rawCode) { }
}
