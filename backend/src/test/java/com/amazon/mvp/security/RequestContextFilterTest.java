package com.amazon.mvp.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

/**
 * Tests request ID generation, validation, propagation, and cleanup.
 */
@DisplayName("Request Context Filter Tests")
class RequestContextFilterTest {

    /**
     * Ensures safe client request IDs are propagated and removed from MDC after completion.
     *
     * @throws Exception when the servlet filter fails
     */
    @Test
    @DisplayName("should propagate a valid request ID and clear MDC")
    void shouldPropagateAndClearRequestId() throws Exception {
        RequestContextFilter filter = new RequestContextFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-ID", "checkout-42.trace");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader("X-Request-ID")).isEqualTo("checkout-42.trace");
        assertThat(MDC.get("requestId")).isNull();
    }

    /**
     * Ensures a request ID containing unsafe characters is replaced with a generated value.
     *
     * @throws Exception when the servlet filter fails
     */
    @Test
    @DisplayName("should replace an unsafe client request ID")
    void shouldReplaceUnsafeRequestId() throws Exception {
        RequestContextFilter filter = new RequestContextFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-ID", "bad\r\nforged");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader("X-Request-ID")).matches("[0-9a-f-]{36}");
    }
}
