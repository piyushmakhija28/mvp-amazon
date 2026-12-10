package com.amazon.mvp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tests bounded rate-limit behavior for public authentication endpoints.
 */
@DisplayName("API Rate Limit Filter Tests")
class ApiRateLimitFilterTest {

    @Test
    @DisplayName("should open a fresh window at the exact expiry boundary")
    void shouldResetWindowAtExpiryBoundary() throws Exception {
        AtomicLong clock = new AtomicLong(100L);
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 1, clock::get);
        AtomicInteger forwarded = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (request, response) -> forwarded.incrementAndGet();

        filter.doFilter(request("/api/v1/auth/login"), new MockHttpServletResponse(), chain);
        MockHttpServletResponse limited = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/auth/login"), limited, chain);
        assertThat(limited.getStatus()).isEqualTo(429);

        clock.addAndGet(60_000_000_000L);
        MockHttpServletResponse afterExpiry = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/auth/login"), afterExpiry, chain);

        assertThat(afterExpiry.getStatus()).isEqualTo(200);
        assertThat(forwarded).hasValue(2);
    }

    @Test
    @DisplayName("should isolate limits by client address and credential endpoint")
    void shouldUseIndependentClientAndEndpointBuckets() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 1, () -> 1L);
        AtomicInteger forwarded = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (request, response) -> forwarded.incrementAndGet();

        filter.doFilter(request("/api/v1/auth/login"), new MockHttpServletResponse(), chain);
        MockHttpServletRequest otherEndpoint = request("/api/v1/auth/signup");
        MockHttpServletResponse endpointResponse = new MockHttpServletResponse();
        filter.doFilter(otherEndpoint, endpointResponse, chain);
        MockHttpServletRequest otherClient = request("/api/v1/auth/login");
        otherClient.setRemoteAddr("192.0.2.26");
        MockHttpServletResponse clientResponse = new MockHttpServletResponse();
        filter.doFilter(otherClient, clientResponse, chain);

        assertThat(endpointResponse.getStatus()).isEqualTo(200);
        assertThat(clientResponse.getStatus()).isEqualTo(200);
        assertThat(forwarded).hasValue(3);
    }

    @Test
    @DisplayName("should ignore untrusted forwarded address headers")
    void shouldIgnoreUntrustedForwardedAddressHeaders() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 1, () -> 1L);
        AtomicInteger forwarded = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (request, response) -> forwarded.incrementAndGet();

        MockHttpServletRequest first = request("/api/v1/auth/login");
        first.addHeader("X-Forwarded-For", "198.51.100.1");
        filter.doFilter(first, new MockHttpServletResponse(), chain);

        MockHttpServletRequest spoofed = request("/api/v1/auth/login");
        spoofed.addHeader("X-Forwarded-For", "203.0.113.99");
        MockHttpServletResponse rejected = new MockHttpServletResponse();
        filter.doFilter(spoofed, rejected, chain);

        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(forwarded).hasValue(1);
    }

    @Test
    @DisplayName("should use remote address supplied by a trusted forwarded-header wrapper")
    void shouldUseTrustedForwardedAddressWrapper() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 1, () -> 1L);
        AtomicInteger forwarded = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (request, response) -> forwarded.incrementAndGet();

        filter.doFilter(request("/api/v1/auth/login"), new MockHttpServletResponse(), chain);
        MockHttpServletRequest proxied = request("/api/v1/auth/login");
        HttpServletRequestWrapper trustedClientAddress = new HttpServletRequestWrapper(proxied) {
            @Override
            public String getRemoteAddr() {
                return "198.51.100.22";
            }
        };
        MockHttpServletResponse accepted = new MockHttpServletResponse();
        filter.doFilter(trustedClientAddress, accepted, chain);

        assertThat(accepted.getStatus()).isEqualTo(200);
        assertThat(forwarded).hasValue(2);
    }

    @Test
    @DisplayName("should reject a non-positive configured limit")
    void shouldRejectNonPositiveLimit() {
        assertThatThrownBy(() -> new ApiRateLimitFilter(JsonMapper.builder().build(), true, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApiRateLimitFilter(JsonMapper.builder().build(), true, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Ensures a client that exceeds its configured request window receives HTTP 429.
     *
     * @throws Exception when the servlet filter fails
     */
    @Test
    @DisplayName("should reject requests after the per-IP limit")
    void shouldRejectAfterConfiguredLimit() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 2);
        AtomicInteger forwarded = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (request, response) -> forwarded.incrementAndGet();

        filter.doFilter(request("/api/v1/auth/login"), new MockHttpServletResponse(), chain);
        filter.doFilter(request("/api/v1/auth/login"), new MockHttpServletResponse(), chain);
        MockHttpServletResponse rejected = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/auth/login"), rejected, chain);

        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(rejected.getHeader("Retry-After")).isEqualTo("60");
        assertThat(rejected.getContentAsString()).contains("Too many requests");
        assertThat(forwarded).hasValue(2);
    }

    /**
     * Ensures unrelated routes and non-POST requests bypass the public-auth limiter.
     *
     * @throws Exception when the servlet filter fails
     */
    @Test
    @DisplayName("should pass through unrelated routes")
    void shouldPassThroughUnrelatedRoutes() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(JsonMapper.builder().build(), true, 1);
        MockHttpServletRequest request = request("/api/v1/products");
        request.setMethod("GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(200);
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setRequestURI(path);
        request.setRemoteAddr("192.0.2.25");
        return request;
    }
}
