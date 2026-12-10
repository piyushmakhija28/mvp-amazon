package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.form.RefreshTokenForm;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/** Verifies refresh-token rotation and replay defense with simultaneous requests against the real database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Refresh token concurrency integration tests")
class RefreshTokenConcurrencyIntegrationTest extends IntegrationTestSupport {

    /** Verifies only one concurrent rotation wins and reuse revokes its token family. */
    @Test
    @DisplayName("should serialize concurrent refresh rotation and revoke replayed token family")
    void shouldSerializeConcurrentRefreshAndRevokeTokenFamily() throws Exception {
        String email = uniqueEmail("refresh-race");
        signUpCustomer("Refresh Race User", email, DEFAULT_TEST_PASSWORD, null);
        AuthTokenDto originalTokens = loginAndVerify2fa(email, DEFAULT_TEST_PASSWORD);
        RefreshTokenForm originalForm = new RefreshTokenForm();
        originalForm.setRefreshToken(originalTokens.getRefreshToken());

        List<MvcResult> responses = runAtSameTime(
                () -> refresh(originalForm),
                () -> refresh(originalForm));

        assertThat(responses).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(200, 401);
        MvcResult winner = responses.stream()
                .filter(result -> result.getResponse().getStatus() == 200)
                .findFirst()
                .orElseThrow();
        AuthTokenDto rotatedTokens = objectMapper.treeToValue(
                objectMapper.readTree(winner.getResponse().getContentAsString()).path("data"), AuthTokenDto.class);
        RefreshTokenForm replayedSuccessor = new RefreshTokenForm();
        replayedSuccessor.setRefreshToken(rotatedTokens.getRefreshToken());

        assertThat(refresh(replayedSuccessor).getResponse().getStatus()).isEqualTo(401);
    }

    private MvcResult refresh(RefreshTokenForm form) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andReturn();
    }

    private List<MvcResult> runAtSameTime(Callable<MvcResult> first, Callable<MvcResult> second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<MvcResult> firstResult = executor.submit(awaitStart(first, ready, start));
            Future<MvcResult> secondResult = executor.submit(awaitStart(second, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<MvcResult> results = new ArrayList<>();
            results.add(firstResult.get(30, TimeUnit.SECONDS));
            results.add(secondResult.get(30, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Callable<MvcResult> awaitStart(Callable<MvcResult> action, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent refresh start barrier timed out");
            }
            return action.call();
        };
    }
}
