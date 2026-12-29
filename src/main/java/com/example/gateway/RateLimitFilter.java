package com.example.gateway;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private final StringRedisTemplate redisTemplate;

    @Value("${rate-limit.limit-per-minute:5}")
    private int limitPerMinute;

    @Value("${rate-limit.window-ttl-seconds:70}")
    private long windowTtlSeconds;

    @Value("${rate-limit.retry-after-cap-seconds:60}")
    private long retryAfterCapSeconds;

    public RateLimitFilter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/".equals(path) || "/health".equals(path) || path.startsWith("/error");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String userId = request.getHeader("X-User-Id");
        if (userId == null || userId.isBlank()) {
            userId = "guest";
        }

        long window = System.currentTimeMillis() / 60000;
        String key = "rl:" + userId + ":" + window;

        long currentCount;

        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count == null) {
                log.warn("Redis returned null count for key={}, failing open", key);
                filterChain.doFilter(request, response);
                return;
            }
            if (count == 1L) {
                redisTemplate.expire(key, Duration.ofSeconds(windowTtlSeconds));
            }
            currentCount = count;
        } catch (Exception ex) {
            log.warn("Redis unavailable for key={}, failing open: {}", key, ex.getMessage());
            filterChain.doFilter(request, response);
            return;
        }

        long remaining = Math.max(0, limitPerMinute - currentCount);
        response.setHeader("X-RateLimit-Limit", String.valueOf(limitPerMinute));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (currentCount > limitPerMinute) {
            long retryAfter = retryAfterCapSeconds;
            try {
                Long ttl = redisTemplate.getExpire(key);
                if (ttl != null && ttl > 0) {
                    retryAfter = Math.min(ttl, retryAfterCapSeconds);
                }
            } catch (Exception ex) {
                log.warn("Failed to read TTL for key={}, using fallback Retry-After={}s: {}", key, retryAfterCapSeconds, ex.getMessage());
            }

            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                String.format(
                    "{\"error\":\"Too Many Requests\",\"message\":\"Rate limit exceeded (max %d/min)\",\"retryAfterSeconds\":%d}",
                    limitPerMinute, retryAfter
                )
            );
            return;
        }

        filterChain.doFilter(request, response);
    }
}