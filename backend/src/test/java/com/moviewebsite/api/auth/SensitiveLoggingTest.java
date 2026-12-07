package com.moviewebsite.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.moviewebsite.api.auth.domain.RefreshTokenEntity;
import com.moviewebsite.api.auth.dto.LoginRequest;
import com.moviewebsite.api.auth.dto.RegisterRequest;
import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.auth.service.AuthService;
import com.moviewebsite.api.auth.service.LoginRateLimiter;
import com.moviewebsite.api.config.AppSecurityProperties;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Verifies passwords, JWT secrets, and raw refresh tokens never appear in logs or properties toString (TC-032). */
class SensitiveLoggingTest {

    @Test
    void logsAndConfigStringsNeverExposeSecretsPasswordsOrTokens() {
        String jwtSecret = "unit-test-super-secret-jwt-signing-key-32bytes";
        String rawPassword = "VerySecretUserPass!987";

        AppSecurityProperties props = new AppSecurityProperties(
                true,
                java.util.List.of("http://localhost:3000"),
                new AppSecurityProperties.JwtProperties(jwtSecret, 15, 14),
                new AppSecurityProperties.RateLimitProperties(5, 15));
        assertThat(props.toString()).doesNotContain(jwtSecret);

        Logger apiLogger = (Logger) LoggerFactory.getLogger("com.moviewebsite.api");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        apiLogger.addAppender(appender);

        try {
            Map<UUID, UserEntity> users = new ConcurrentHashMap<>();
            Map<UUID, RefreshTokenEntity> tokens = new ConcurrentHashMap<>();
            UserRepository userRepo = mock(UserRepository.class);
            when(userRepo.save(any())).thenAnswer(inv -> {
                UserEntity u = inv.getArgument(0);
                users.put(u.getId(), u);
                return u;
            });
            when(userRepo.findByEmail(any())).thenAnswer(inv -> users.values().stream()
                    .filter(u -> u.getEmail().equals(inv.getArgument(0)))
                    .findFirst());
            RefreshTokenRepository tokenRepo = mock(RefreshTokenRepository.class);
            when(tokenRepo.save(any())).thenAnswer(inv -> {
                RefreshTokenEntity t = inv.getArgument(0);
                tokens.put(t.getId(), t);
                return t;
            });
            when(tokenRepo.findByTokenHashWithUser(any())).thenAnswer(inv -> tokens.values().stream()
                    .filter(t -> t.getTokenHash().equals(inv.getArgument(0)))
                    .findFirst());

            AuthService authService = new AuthService(
                    userRepo,
                    tokenRepo,
                    new BCryptPasswordEncoder(4),
                    new JwtService(props),
                    new LoginRateLimiter(props));

            authService.register(new RegisterRequest("sec@example.com", "SecUser", rawPassword));
            var session = authService.login(new LoginRequest("sec@example.com", rawPassword), "127.0.0.1");
            var rotated = authService.refresh(session.refreshToken());

            // Replay revoked token to trigger security warning log
            assertThatThrownBy(() -> authService.refresh(session.refreshToken()))
                    .isInstanceOf(InvalidCredentialsException.class);

            String allLogs = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce("", (a, b) -> a + "\n" + b);

            assertThat(allLogs).doesNotContain(rawPassword);
            assertThat(allLogs).doesNotContain(jwtSecret);
            assertThat(allLogs).doesNotContain(session.accessToken());
            assertThat(allLogs).doesNotContain(session.refreshToken());
            assertThat(allLogs).doesNotContain(rotated.refreshToken());
        } finally {
            apiLogger.detachAppender(appender);
        }
    }
}
