package com.amazon.mvp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full Spring Boot application context smoke test under the dev profile.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("AmazonMvpApplication Context Test")
class AmazonMvpApplicationTest {

    /**
     * Verifies that the Spring Boot application context loads cleanly with H2 and Flyway.
     */
    @Test
    @DisplayName("should load Spring Boot application context cleanly")
    void shouldLoadContext() {
    }
}
