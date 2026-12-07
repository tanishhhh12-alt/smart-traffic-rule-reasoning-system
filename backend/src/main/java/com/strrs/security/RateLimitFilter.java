package com.strrs.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.strrs.dto.CommonDtos.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final boolean enabled;
    private final int authPerMinute;
    private final int aiPerMinute;
    private final int aiPerDay;
    private final ObjectMapper objectMapper;

    private final Map<String, Window> minuteWindows = new ConcurrentHashMap<>();
    private final Map<String, Window> dayWindows = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${strrs.rate-limit.enabled:true}") boolean enabled,
                           @Value("${strrs.rate-limit.auth-per-minute:10}") int authPerMinute,
                           @Value("${strrs.rate-limit.ai-per-minute:10}") int aiPerMinute,
                           @Value("${strrs.rate-limit.ai-per-day:100}") int aiPerDay,
                           ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.authPerMinute = authPerMinute;
        this.aiPerMinute = aiPerMinute;
        this.aiPerDay = aiPerDay;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String ip = clientIp(request);
        boolean authEndpoint = path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/refresh");
        boolean aiEndpoint = path.equals("/api/ai/ask");

        if (authEndpoint) {
            if (exceeded("ip:" + ip, minuteWindows, authPerMinute, 60)) {
                reject(response, request, 60, "Too many authentication attempts. Please wait and try again.");
                return;
            }
        }

        if (aiEndpoint) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String identity = auth != null && auth.isAuthenticated()
                    && !"anonymousUser".equals(auth.getPrincipal())
                    ? "user:" + auth.getName()
                    : "ip:" + ip;
            if (exceeded(identity, minuteWindows, aiPerMinute, 60)) {
                reject(response, request, 60, "AI query rate limit reached. Please wait a minute and try again.");
                return;
            }
            if (exceeded("day:" + identity, dayWindows, aiPerDay, 86400)) {
                reject(response, request, secondsUntilTomorrow(), "Daily AI query limit reached. Try again tomorrow.");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private boolean exceeded(String key, Map<String, Window> windows, int limit, long windowSeconds) {
        long now = Instant.now().getEpochSecond();
        Window window = windows.compute(key, (k, existing) -> {
            if (existing == null || now >= existing.resetAt) {
                return new Window(now + windowSeconds, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (windows.size() > 5000) {
            windows.entrySet().removeIf(e -> now >= e.getValue().resetAt);
        }
        return window.count.get() > limit;
    }

    private long secondsUntilTomorrow() {
        java.time.LocalDateTime now = LocalDateTime.now();
        java.time.LocalDateTime tomorrow = now.toLocalDate().plusDays(1).atStartOfDay();
        return Math.max(1, java.time.Duration.between(now, tomorrow).getSeconds());
    }

    private void reject(HttpServletResponse response, HttpServletRequest request, long retryAfter, String message)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiError body = new ApiError(LocalDateTime.now(), 429, "Too Many Requests", message,
                request.getRequestURI(), null);
        objectMapper.writeValue(response.getWriter(), body);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static final class Window {
        private final long resetAt;
        private final AtomicInteger count;

        private Window(long resetAt, AtomicInteger count) {
            this.resetAt = resetAt;
            this.count = count;
        }
    }
}
