package com.moviewebsite.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.domain.RefreshTokenEntity;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Full PostgreSQL 16 + Flyway + JPA integration test covering registration, authentication,
 * refresh-token rotation, token reuse detection, logout, rate limiting, and CSRF enforcement.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class AuthAndSessionIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndRejectsConflictsAndInvalidDtos_TC021_TC022_TC023()
            throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "  ITUser@Example.com ",
                                  "displayName": "ITUser",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ituser@example.com"))
                .andExpect(jsonPath("$.displayName").value("ITUser"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        UserEntity persisted = userRepository.findByEmail("ituser@example.com").orElseThrow();
        assertThat(persisted.getRole()).isEqualTo(UserRole.USER);
        assertThat(persisted.getPasswordHash()).startsWith("$2");
        assertThat(persisted.getPasswordHash()).isNotEqualTo("Password123!");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "ituser@example.com",
                                  "displayName": "Duplicate",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invalid",
                                  "displayName": "X",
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
    void loginGenericErrorsRateLimitAndHashedRefreshTokenPersistence_TC024_TC025_TC026()
            throws Exception {
        registerUser("ratelimit@example.com", "RateUser", "Password123!");

        // Generic 401 for unknown email vs wrong password
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("192.0.2.10");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"ratelimit@example.com\",\"password\":\"WrongPass!\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("192.0.2.10");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ratelimit@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));

        // Valid login from distinct client IP
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("192.0.2.11");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ratelimit@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ratelimit@example.com"))
                .andReturn();

        List<String> cookies = loginRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cookies).anySatisfy(c -> assertThat(c)
                .contains("access_token=")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/api/v1"));
        assertThat(cookies).anySatisfy(c -> assertThat(c)
                .contains("refresh_token=")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/api/v1/auth"));

        String rawRefresh = extractCookie(cookies, AuthCookieService.REFRESH_COOKIE_NAME);
        List<RefreshTokenEntity> persistedTokens = refreshTokenRepository.findAll();
        assertThat(persistedTokens).hasSize(1);
        assertThat(persistedTokens.get(0).getTokenHash()).hasSize(64);
        assertThat(persistedTokens.get(0).getTokenHash()).isNotEqualTo(rawRefresh);
        assertThat(persistedTokens.get(0).getRevokedAt()).isNull();
    }

    @Test
    void fullRotationReuseDetectionLogoutAndCsrfPersistAgainstLivePostgres_TC027_TC028_TC029_TC030_TC031()
            throws Exception {
        registerUser("session@example.com", "SessionUser", "Password123!");

        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String xsrf = extractCookie(
                csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        MvcResult login1 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"session@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        List<String> cookies1 = login1.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String access1 = extractCookie(cookies1, AuthCookieService.ACCESS_COOKIE_NAME);
        String refresh1 = extractCookie(cookies1, AuthCookieService.REFRESH_COOKIE_NAME);

        // /users/me anonymous vs tampered vs valid JWT cookie
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "bad.jwt.value")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, access1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("session@example.com"))
                .andExpect(jsonPath("$.displayName").value("SessionUser"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Missing/mismatched CSRF rejected with 403
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", "wrong-csrf-token"))
                .andExpect(status().isForbidden());

        // TC-027: Valid refresh rotates DB row within same family_id
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("session@example.com"))
                .andReturn();

        String refresh2 = extractCookie(
                refreshRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                AuthCookieService.REFRESH_COOKIE_NAME);
        assertThat(refresh2).isNotEqualTo(refresh1);

        List<RefreshTokenEntity> afterRotation = refreshTokenRepository.findAll();
        assertThat(afterRotation).hasSize(2);
        UUID familyId = afterRotation.get(0).getFamilyId();
        assertThat(afterRotation).allSatisfy(t -> assertThat(t.getFamilyId()).isEqualTo(familyId));
        assertThat(afterRotation.stream().filter(t -> t.getRevokedAt() != null)).hasSize(1);
        assertThat(afterRotation.stream().filter(t -> t.getRevokedAt() == null)).hasSize(1);

        // TC-028: Replaying rotated refresh1 revokes the entire family in live PostgreSQL
        MvcResult reuseRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh1),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(reuseRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).contains("access_token=").contains("Max-Age=0"))
                .anySatisfy(c -> assertThat(c).contains("refresh_token=").contains("Max-Age=0"));
        assertThat(refreshTokenRepository.findAll())
                .hasSize(2)
                .allSatisfy(t -> assertThat(t.getRevokedAt()).isNotNull());

        // Active descendant refresh2 is now revoked in DB too
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh2),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
                .andExpect(status().isUnauthorized());

        // TC-029: New login -> CSRF-protected logout revokes DB token & clears cookies
        MvcResult login2 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"session@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh3 = extractCookie(
                login2.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                AuthCookieService.REFRESH_COOKIE_NAME);

        MvcResult logoutRes = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh3),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(logoutRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).contains("access_token=").contains("Max-Age=0"))
                .anySatisfy(c -> assertThat(c).contains("refresh_token=").contains("Max-Age=0"));
        assertThat(refreshTokenRepository.findAll())
                .hasSize(3)
                .allSatisfy(t -> assertThat(t.getRevokedAt()).isNotNull());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh3),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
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

    private String extractCookie(List<String> headers, String name) {
        return headers.stream()
                .filter(h -> h.startsWith(name + "="))
                .findFirst()
                .map(h -> h.substring((name + "=").length()).split(";", 2)[0])
                .orElseThrow(() -> new AssertionError("Missing cookie: " + name));
    }
}
