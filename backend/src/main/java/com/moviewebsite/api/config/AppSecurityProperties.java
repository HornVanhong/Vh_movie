package com.moviewebsite.api.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Security configuration properties bound from {@code app.security.*}. */
@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        boolean cookieSecure,
        List<String> corsAllowedOrigins,
        JwtProperties jwt,
        RateLimitProperties rateLimit
) {
    /** JWT and refresh-token configuration. */
    public record JwtProperties(
            String secret,
            long accessTtlMinutes,
            long refreshTtlDays
    ) {
        public JwtProperties {
            if (accessTtlMinutes <= 0) accessTtlMinutes = 15;
            if (refreshTtlDays <= 0) refreshTtlDays = 14;
        }

        @Override
        public String toString() {
            return "JwtProperties[secret=***, accessTtlMinutes=" + accessTtlMinutes
                    + ", refreshTtlDays=" + refreshTtlDays + "]";
        }
    }

    /** Brute-force login rate-limit configuration. */
    public record RateLimitProperties(
            int loginMaxAttempts,
            long loginWindowMinutes
    ) {
        public RateLimitProperties {
            if (loginMaxAttempts <= 0) loginMaxAttempts = 5;
            if (loginWindowMinutes <= 0) loginWindowMinutes = 15;
        }
    }

    public AppSecurityProperties {
        if (corsAllowedOrigins == null || corsAllowedOrigins.isEmpty()) {
            corsAllowedOrigins = List.of("http://localhost:3000");
        }
        if (jwt == null) {
            jwt = new JwtProperties("", 15, 14);
        }
        if (rateLimit == null) {
            rateLimit = new RateLimitProperties(5, 15);
        }
    }
}
