package com.moviewebsite.api.auth.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.moviewebsite.api.auth.error.RateLimitExceededException;
import com.moviewebsite.api.config.AppSecurityProperties;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

/** Enforces fixed-window brute-force rate limiting on failed login attempts. */
@Service
public class LoginRateLimiter {

    private final int maxAttempts;
    private final long windowSeconds;
    private final Cache<String, AtomicInteger> failureCounters;

    public LoginRateLimiter(AppSecurityProperties properties) {
        this.maxAttempts = properties.rateLimit().loginMaxAttempts();
        long windowMinutes = properties.rateLimit().loginWindowMinutes();
        this.windowSeconds = windowMinutes * 60;
        this.failureCounters = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(windowMinutes))
                .maximumSize(10_000)
                .build();
    }

    public void checkAllowed(String clientIp, String normalizedEmail) {
        String key = buildKey(clientIp, normalizedEmail);
        AtomicInteger counter = failureCounters.getIfPresent(key);
        if (counter != null && counter.get() >= maxAttempts) {
            throw new RateLimitExceededException(windowSeconds);
        }
    }

    public void recordFailure(String clientIp, String normalizedEmail) {
        String key = buildKey(clientIp, normalizedEmail);
        AtomicInteger counter = failureCounters.get(key, k -> new AtomicInteger(0));
        counter.incrementAndGet();
    }

    public void reset(String clientIp, String normalizedEmail) {
        failureCounters.invalidate(buildKey(clientIp, normalizedEmail));
    }

    private String buildKey(String clientIp, String normalizedEmail) {
        String safeIp = (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
        return safeIp + ":" + normalizedEmail;
    }
}
