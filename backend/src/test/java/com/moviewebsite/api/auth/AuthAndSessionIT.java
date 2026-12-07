package com.moviewebsite.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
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

/** Full PostgreSQL 16 + Flyway + JPA integration test for auth & token rotation (requires Docker). */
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

    @Test
    void fullAuthLifecyclePersistsInPostgres() throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String xsrf = extractCookie(csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"it@example.com\",\"displayName\":\"ITUser\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated());

        assertThat(userRepository.existsByEmail("it@example.com")).isTrue();

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"it@example.com\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        List<String> cookies = loginRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String access = extractCookie(cookies, AuthCookieService.ACCESS_COOKIE_NAME);
        String refresh = extractCookie(cookies, AuthCookieService.REFRESH_COOKIE_NAME);

        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, access)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("ITUser"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(
                                new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refresh),
                                new Cookie("XSRF-TOKEN", xsrf))
                        .header("X-CSRF-TOKEN", xsrf))
                .andExpect(status().isOk());

        assertThat(refreshTokenRepository.count()).isEqualTo(2L);
    }

    private String extractCookie(List<String> headers, String name) {
        return headers.stream()
                .filter(h -> h.startsWith(name + "="))
                .findFirst()
                .map(h -> h.substring((name + "=").length()).split(";", 2)[0])
                .orElseThrow();
    }
}
