package com.moviewebsite.api.watchlist;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Full PostgreSQL 16 + WireMock integration tests for personal watchlist endpoints (TC-034–TC-038).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class WatchlistControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static WireMockServer wireMock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WatchlistRepository watchlistRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CacheManager cacheManager;

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMock != null) {
            wireMock.stop();
        }
    }

    @DynamicPropertySource
    static void overrideProps(DynamicPropertyRegistry registry) {
        registry.add("app.tmdb.base-url", () -> wireMock.baseUrl());
        registry.add("app.tmdb.api-key", () -> "wiremock-watchlist-key");
    }

    @BeforeEach
    void resetState() {
        watchlistRepository.deleteAllInBatch();
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        wireMock.resetAll();
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::clear);
        stubMovie(550L, "Fight Club", "/fight.jpg", "1999-10-15");
        stubMovie(603L, "The Matrix", "/matrix.jpg", "1999-03-31");
        stubMovie(680L, "Pulp Fiction", null, "1994-10-14");
    }

    @Test
    void anonymousWatchlistRequestsAreRejected_TC036() throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String csrf = extractCookie(csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        mockMvc.perform(get("/api/v1/users/me/watchlist")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me/watchlist/550/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(new Cookie("XSRF-TOKEN", csrf))
                        .header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":550}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/users/me/watchlist/550")
                        .cookie(new Cookie("XSRF-TOKEN", csrf))
                        .header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void addDuplicatePreventionStatusMissingMovieAndCsrfWorkInPostgres_TC034_TC035()
            throws Exception {
        UserSession session = registerAndLogin("alice.w@example.com", "AliceW");

        // Missing CSRF token fails with 403
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, session.accessCookie()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":550}"))
                .andExpect(status().isForbidden());

        // TC-034: Add movie 550 saves snapshot
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(session.cookies())
                        .header("X-CSRF-TOKEN", session.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":550}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tmdbMovieId").value(550))
                .andExpect(jsonPath("$.movieTitle").value("Fight Club"))
                .andExpect(jsonPath("$.posterPath").value("/fight.jpg"))
                .andExpect(jsonPath("$.releaseYear").value(1999));

        List<WatchlistItemEntity> rows = watchlistRepository.findAll();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getMovieTitle()).isEqualTo("Fight Club");

        mockMvc.perform(get("/api/v1/users/me/watchlist/550/status")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, session.accessCookie())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inWatchlist").value(true));

        // TC-035: Duplicate add returns 409 Conflict with single row in PostgreSQL
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(session.cookies())
                        .header("X-CSRF-TOKEN", session.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":550}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WATCHLIST_ALREADY_EXISTS"));
        assertThat(watchlistRepository.count()).isEqualTo(1L);

        // Nonexistent movie returns 404 without inserting row
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/99999999"))
                .willReturn(aResponse().withStatus(404).withBody("{\"status_code\":34}")));
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(session.cookies())
                        .header("X-CSRF-TOKEN", session.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":99999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        assertThat(watchlistRepository.count()).isEqualTo(1L);
    }

    @Test
    void isolationAcrossUsersOrderingNewestFirstAndOwnerOnlyDelete_TC037_TC038() throws Exception {
        UserSession userA = registerAndLogin("usera.w@example.com", "UserA");
        UserSession userB = registerAndLogin("userb.w@example.com", "UserB");

        addMovie(userA, 550L);
        Thread.sleep(15);
        addMovie(userA, 603L);
        addMovie(userB, 680L);

        // TC-037: User A ignores forged userId query param and sees own newest-first items only
        String userBId = userRepository.findByEmail("userb.w@example.com").orElseThrow().getId().toString();
        mockMvc.perform(get("/api/v1/users/me/watchlist")
                        .queryParam("userId", userBId)
                        .queryParam("page", "1")
                        .queryParam("size", "20")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, userA.accessCookie())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].tmdbMovieId").value(603))
                .andExpect(jsonPath("$.items[1].tmdbMovieId").value(550));

        // TC-038: User A cannot delete User B's movie (680) -> 404, row preserved
        mockMvc.perform(delete("/api/v1/users/me/watchlist/680")
                        .cookie(userA.cookies())
                        .header("X-CSRF-TOKEN", userA.csrfToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WATCHLIST_ITEM_NOT_FOUND"));
        assertThat(watchlistRepository.count()).isEqualTo(3L);

        // User A deletes own movie (550) -> 204, row removed while User B's row stays
        mockMvc.perform(delete("/api/v1/users/me/watchlist/550")
                        .cookie(userA.cookies())
                        .header("X-CSRF-TOKEN", userA.csrfToken()))
                .andExpect(status().isNoContent());
        assertThat(watchlistRepository.count()).isEqualTo(2L);
    }

    private void addMovie(UserSession session, long tmdbMovieId) throws Exception {
        mockMvc.perform(post("/api/v1/users/me/watchlist")
                        .cookie(session.cookies())
                        .header("X-CSRF-TOKEN", session.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tmdbMovieId\":" + tmdbMovieId + "}"))
                .andExpect(status().isCreated());
    }

    private void stubMovie(long id, String title, String posterPath, String releaseDate) {
        String posterJson = posterPath == null ? "null" : "\"" + posterPath + "\"";
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/" + id))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "id": %d,
                                  "title": "%s",
                                  "overview": "Overview",
                                  "poster_path": %s,
                                  "release_date": "%s",
                                  "genres": [],
                                  "credits": { "cast": [] },
                                  "videos": { "results": [] }
                                }
                                """.formatted(id, title, posterJson, releaseDate))));
    }

    private UserSession registerAndLogin(String email, String displayName) throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String csrf = extractCookie(csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","displayName":"%s","password":"Password123!"}
                                """.formatted(email, displayName)))
                .andExpect(status().isCreated());

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Password123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();

        String access = extractCookie(
                loginRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                AuthCookieService.ACCESS_COOKIE_NAME);
        return new UserSession(access, csrf);
    }

    private String extractCookie(List<String> headers, String name) {
        return headers.stream()
                .filter(h -> h.startsWith(name + "="))
                .findFirst()
                .map(h -> h.substring((name + "=").length()).split(";", 2)[0])
                .orElseThrow();
    }

    private record UserSession(String accessCookie, String csrfToken) {
        Cookie[] cookies() {
            return new Cookie[] {
                new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, accessCookie),
                new Cookie("XSRF-TOKEN", csrfToken)
            };
        }
    }
}
