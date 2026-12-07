package com.moviewebsite.api.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Security configuration properties bound from {@code app.security.*}. */
@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        boolean cookieSecure,
        List<String> corsAllowedOrigins
) {
    public AppSecurityProperties {
        if (corsAllowedOrigins == null || corsAllowedOrigins.isEmpty()) {
            corsAllowedOrigins = List.of("http://localhost:3000");
        }
    }
}
