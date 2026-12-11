package com.amazon.mvp.security;

import com.amazon.mvp.dto.ApiResponseDto;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies bounded per-process request limits to public credential and OTP endpoints.
 */
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_NANOS = 60_000_000_000L;
    private static final int MAX_BUCKETS = 20_000;
    private static final int CLEANUP_INTERVAL = 256;

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int requestsPerMinute;
    private final LongSupplier nanoTime;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong requestSequence = new AtomicLong();

    /**
     * Creates the rate-limit filter.
     *
     * @param objectMapper JSON serializer for rate-limit errors
     * @param enabled whether the filter should enforce limits
     * @param requestsPerMinute maximum requests in one endpoint/IP window
     */
    public ApiRateLimitFilter(ObjectMapper objectMapper, boolean enabled, int requestsPerMinute) {
        this(objectMapper, enabled, requestsPerMinute, System::nanoTime);
    }

    ApiRateLimitFilter(ObjectMapper objectMapper, boolean enabled, int requestsPerMinute, LongSupplier nanoTime) {
        if (requestsPerMinute < 1) {
            throw new IllegalArgumentException("Rate limit must be positive");
        }
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.requestsPerMinute = requestsPerMinute;
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
    }

    /**
     * Determines whether a request is eligible for rate limiting.
     *
     * @param request current HTTP request
     * @return true when the request should bypass this filter
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !isLimitedEndpoint(request);
    }

    /**
     * Enforces the configured per-IP window before forwarding an eligible request.
     *
     * @param request current HTTP request
     * @param response current HTTP response
     * @param filterChain remaining servlet filters
     * @throws ServletException when a downstream filter fails
     * @throws IOException when writing the rate-limit response fails
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        long now = nanoTime.getAsLong();
        String key = request.getRemoteAddr() + ':' + request.getRequestURI();
        if (requestSequence.incrementAndGet() % CLEANUP_INTERVAL == 0) {
            evictExpiredWindows(now);
        }
        if (!tryAcquire(key, now)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", "60");
            objectMapper.writeValue(
                    response.getOutputStream(),
                    ApiResponseDto.error("Too many requests. Please try again shortly.", HttpStatus.TOO_MANY_REQUESTS.value()));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isLimitedEndpoint(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI();
        return path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/signup")
                || path.equals("/api/v1/auth/verify-2fa")
                || path.equals("/api/v1/auth/resend-2fa")
                || path.equals("/api/v1/auth/refresh")
                || path.equals("/api/v1/auth/forgot-password")
                || path.equals("/api/v1/auth/reset-password")
                || path.equals("/api/v1/payments/verify")
                || path.equals("/api/v1/payments/confirm")
                || path.equals("/api/v1/payments/verify/razorpay");
    }

    private boolean tryAcquire(String key, long now) {
        if (!windows.containsKey(key)) {
            synchronized (windows) {
                if (!windows.containsKey(key)) {
                    if (windows.size() >= MAX_BUCKETS) {
                        evictExpiredWindows(now);
                    }
                    if (windows.size() >= MAX_BUCKETS) {
                        return false;
                    }
                    windows.put(key, new Window(now, 1));
                    return true;
                }
            }
        }
        boolean[] accepted = {false};
        windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startedAtNanos >= WINDOW_NANOS) {
                accepted[0] = true;
                return new Window(now, 1);
            }
            if (current.requestCount < requestsPerMinute) {
                current.requestCount++;
                accepted[0] = true;
            }
            return current;
        });
        return accepted[0];
    }

    private void evictExpiredWindows(long now) {
        windows.entrySet().removeIf(entry -> now - entry.getValue().startedAtNanos >= WINDOW_NANOS);
    }

    private static final class Window {

        private final long startedAtNanos;
        private int requestCount;

        private Window(long startedAtNanos, int requestCount) {
            this.startedAtNanos = startedAtNanos;
            this.requestCount = requestCount;
        }
    }
}
