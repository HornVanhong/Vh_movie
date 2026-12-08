package com.moviewebsite.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.domain.RefreshTokenEntity;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Full Spring Security + AuthController + UserController tests with in-memory repositories
 * (TC-021 through TC-031).
 */
@SpringBootTest(
        properties = {
            "spring.autoconfigure.exclude="
                    + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerSecurityTest {

    @TestConfiguration
    static class InMemoryPersistenceConfig {
        final Map<UUID, UserEntity> users = new ConcurrentHashMap<>();
        final Map<UUID, RefreshTokenEntity> tokens = new ConcurrentHashMap<>();

        @Bean
        @Primary
        UserRepository userRepository() {
            UserRepository repo = mock(UserRepository.class);
            when(repo.save(any(UserEntity.class))).thenAnswer(inv -> {
                UserEntity entity = inv.getArgument(0);
                boolean dup = users.values().stream()
                        .anyMatch(u -> !u.getId().equals(entity.getId()) && u.getEmail().equals(entity.getEmail()));
                if (dup) {
                    throw new DataIntegrityViolationException("uq_users_email");
                }
                users.put(entity.getId(), entity);
                return entity;
            });
            when(repo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(users.get(inv.getArgument(0))));
            // FR-021: the JWT filter reads the stored role and status on every request.
            when(repo.findAuthStateById(any(UUID.class))).thenAnswer(inv -> Optional
                    .ofNullable(users.get(inv.getArgument(0)))
                    .map(u -> new com.moviewebsite.api.user.domain.UserAuthState() {
                        public com.moviewebsite.api.user.domain.UserRole getRole() { return u.getRole(); }
                        public com.moviewebsite.api.user.domain.UserStatus getStatus() { return u.getStatus(); }
                    }));
            when(repo.findByEmail(any(String.class))).thenAnswer(inv -> {
                String email = inv.getArgument(0);
                return users.values().stream().filter(u -> u.getEmail().equals(email)).findFirst();
            });
            when(repo.existsByEmail(any(String.class))).thenAnswer(inv -> {
                String email = inv.getArgument(0);
                return users.values().stream().anyMatch(u -> u.getEmail().equals(email));
            });
            return repo;
        }

        @Bean
        @Primary
        RefreshTokenRepository refreshTokenRepository() {
            RefreshTokenRepository repo = mock(RefreshTokenRepository.class);
            when(repo.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> {
                RefreshTokenEntity entity = inv.getArgument(0);
                boolean dup = tokens.values().stream()
                        .anyMatch(t -> !t.getId().equals(entity.getId())
                                && t.getTokenHash().equals(entity.getTokenHash()));
                if (dup) {
                    throw new DataIntegrityViolationException("uq_refresh_tokens_hash");
                }
                tokens.put(entity.getId(), entity);
                return entity;
            });
            when(repo.findByTokenHashWithUser(any(String.class))).thenAnswer(inv -> {
                String hash = inv.getArgument(0);
                return tokens.values().stream().filter(t -> t.getTokenHash().equals(hash)).findFirst();
            });
            when(repo.revokeActiveFamilyTokens(any(UUID.class), any(UUID.class), any(Instant.class)))
                    .thenAnswer(inv -> {
                        UUID userId = inv.getArgument(0);
                        UUID familyId = inv.getArgument(1);
                        Instant revokedAt = inv.getArgument(2);
                        int count = 0;
                        for (RefreshTokenEntity t : tokens.values()) {
                            if (t.getUser().getId().equals(userId)
                                    && t.getFamilyId().equals(familyId)
                                    && t.getRevokedAt() == null) {
                                t.setRevokedAt(revokedAt);
                                count++;
                            }
                        }
                        return count;
                    });
            return repo;
        }

        @Bean
        @Primary
        WatchlistRepository watchlistRepository() {
            return mock(WatchlistRepository.class);
        }

        @Bean
        @Primary
        ReviewRepository reviewRepository() {
            return mock(ReviewRepository.class);
        }

        @Bean
        @Primary
        com.moviewebsite.api.audit.repository.AdminAuditRepository adminAuditRepository() {
            return mock(com.moviewebsite.api.audit.repository.AdminAuditRepository.class);
        }

        @Bean
        @Primary
        com.moviewebsite.api.catalogue.repository.CatalogueMovieRepository catalogueMovieRepository() {
            return mock(com.moviewebsite.api.catalogue.repository.CatalogueMovieRepository.class);
        }

        @Bean
        @Primary
        com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository catalogueMovieImageRepository() {
            return mock(com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository.class);
        }

        @Bean
        @Primary
        com.moviewebsite.api.catalogue.repository.CatalogueImageDataRepository catalogueImageDataRepository() {
            return mock(com.moviewebsite.api.catalogue.repository.CatalogueImageDataRepository.class);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryPersistenceConfig store;

    @BeforeEach
    void clearStore() {
        store.users.clear();
        store.tokens.clear();
    }

    @Test
    void registerCreatesUserWithNormalizedEmailAndBcryptHash_TC021_TC022_TC023() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "  Alice@Example.com ",
                                  "displayName": "Alice",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.displayName").value("Alice"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        UserEntity stored = store.users.values().iterator().next();
        assertThat(stored.getPasswordHash()).startsWith("$2");
        assertThat(stored.getPasswordHash()).isNotEqualTo("StrongPassword123!");

        // TC-022: Duplicate case-insensitive email
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice@example.com",
                                  "displayName": "Alice2",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        // TC-023: Field validation errors
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "displayName": "A",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("displayName")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")));
    }

    @Test
    void loginSetsHttpOnlyCookiesStoresHashedTokenAndEnforcesRateLimit_TC024_TC025_TC026()
            throws Exception {
        registerUser("bob@example.com", "Bob", "Password1234!");

        // TC-025: Unknown email and wrong password produce identical 401
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\",\"password\":\"Password1234!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // TC-026: 5 failures allowed, 6th triggers 429
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.0.55");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"bob@example.com\",\"password\":\"WrongPass!\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.0.55");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"Password1234!\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));

        // TC-024: Valid login from another IP sets HttpOnly SameSite=Lax cookies and stores SHA-256 hash
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.0.99");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"Password1234!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("bob@example.com"))
                .andReturn();

        List<String> setCookies = loginResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(setCookies).anySatisfy(c -> assertThat(c)
                .contains("access_token=")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/api/v1"));
        assertThat(setCookies).anySatisfy(c -> assertThat(c)
                .contains("refresh_token=")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/api/v1/auth"));

        String rawRefresh = extractCookieValue(setCookies, AuthCookieService.REFRESH_COOKIE_NAME);
        assertThat(store.tokens).hasSize(1);
        RefreshTokenEntity savedToken = store.tokens.values().iterator().next();
        assertThat(savedToken.getTokenHash()).hasSize(64);
        assertThat(savedToken.getTokenHash()).isNotEqualTo(rawRefresh);
    }

    @Test
    void refreshRotatesDetectsReuseAndLogoutRevokes_TC027_TC028_TC029_TC030_TC031()
            throws Exception {
        registerUser("carol@example.com", "Carol", "SecretPass123!");

        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String xsrfCookie = extractCookieValue(
                csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");
        assertThat(xsrfCookie).isNotBlank();

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"carol@example.com\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        List<String> loginCookies = loginRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String access1 = extractCookieValue(loginCookies, AuthCookieService.ACCESS_COOKIE_NAME);
        String refresh1 = extractCookieValue(loginCookies, AuthCookieService.REFRESH_COOKIE_NAME);

        // TC-031: /users/me requires valid access_token cookie
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "tampered.jwt.value")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, access1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("carol@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // TC-030: Missing CSRF header on refresh and logout rejected with 403
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1)))
                .andExpect(status().isForbidden());

        // TC-027: Valid refresh rotates token
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1),
                                new Cookie("XSRF-TOKEN", xsrfCookie))
                        .header("X-CSRF-TOKEN", xsrfCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("carol@example.com"))
                .andReturn();

        String refresh2 = extractCookieValue(
                refreshRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                AuthCookieService.REFRESH_COOKIE_NAME);
        assertThat(refresh2).isNotEqualTo(refresh1);
        assertThat(store.tokens).hasSize(2);

        // TC-028: Replaying refresh1 detects reuse and revokes refresh2 as well
        MvcResult replayRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1),
                                new Cookie("XSRF-TOKEN", xsrfCookie))
                        .header("X-CSRF-TOKEN", xsrfCookie))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(replayRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).contains("refresh_token=").contains("Max-Age=0"));
        assertThat(store.tokens.values()).allSatisfy(t -> assertThat(t.getRevokedAt()).isNotNull());

        // refresh2 is now revoked too
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh2),
                                new Cookie("XSRF-TOKEN", xsrfCookie))
                        .header("X-CSRF-TOKEN", xsrfCookie))
                .andExpect(status().isUnauthorized());

        // Re-login and test TC-029 logout
        MvcResult login2 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"carol@example.com\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh3 = extractCookieValue(
                login2.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                AuthCookieService.REFRESH_COOKIE_NAME);

        MvcResult logoutRes = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh3),
                                new Cookie("XSRF-TOKEN", xsrfCookie))
                        .header("X-CSRF-TOKEN", xsrfCookie))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(logoutRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).contains("access_token=").contains("Max-Age=0"))
                .anySatisfy(c -> assertThat(c).contains("refresh_token=").contains("Max-Age=0"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh3),
                                new Cookie("XSRF-TOKEN", xsrfCookie))
                        .header("X-CSRF-TOKEN", xsrfCookie))
                .andExpect(status().isUnauthorized());
    }

    private void registerUser(String email, String displayName, String password) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","displayName":"%s","password":"%s"}
                                """.formatted(email, displayName, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    private String extractCookieValue(List<String> setCookieHeaders, String name) {
        return setCookieHeaders.stream()
                .filter(h -> h.startsWith(name + "="))
                .findFirst()
                .map(h -> h.substring((name + "=").length()).split(";", 2)[0])
                .orElseThrow(() -> new AssertionError("Missing cookie: " + name));
    }
}
