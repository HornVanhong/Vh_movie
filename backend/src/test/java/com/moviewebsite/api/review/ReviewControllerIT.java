package com.moviewebsite.api.review;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.jayway.jsonpath.JsonPath;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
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
 * Full PostgreSQL 16 + WireMock integration tests for public and owned movie reviews (TC-040–TC-045).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class ReviewControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static WireMockServer wireMock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReviewRepository reviewRepository;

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
        registry.add("app.tmdb.api-key", () -> "wiremock-reviews-key");
    }

    @BeforeEach
    void resetState() {
        reviewRepository.deleteAllInBatch();
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        wireMock.resetAll();
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::clear);
        stubMovie(550L, "Fight Club");
        stubMovie(603L, "The Matrix");
    }

    @Test
    void publicReviewsListAggregateWithZeroAndMultipleReviewsWithoutExposingEmails_TC040()
            throws Exception {
        // Movie with 0 reviews
        mockMvc.perform(get("/api/v1/movies/603/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.reviewCount").value(0))
                .andExpect(jsonPath("$.reviews.items").isEmpty());

        UserSession alice = registerAndLogin("alice.r@example.com", "AliceR");
        UserSession bob = registerAndLogin("bob.r@example.com", "BobR");

        createReview(alice, 550L, 5, "Masterpiece");
        Thread.sleep(15);
        createReview(bob, 550L, 4, "Very gripping");

        // Anonymous request never leaks emails and sets isOwner=false
        mockMvc.perform(get("/api/v1/movies/550/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.reviewCount").value(2))
                .andExpect(jsonPath("$.reviews.items[0].authorDisplayName").value("BobR"))
                .andExpect(jsonPath("$.reviews.items[0].isOwner").value(false))
                .andExpect(jsonPath("$.reviews.items[1].authorDisplayName").value("AliceR"))
                .andExpect(jsonPath("$.reviews.items[1].isOwner").value(false))
                .andExpect(content().string(not(containsString("@example.com"))));

        // Authenticated viewer sees isOwner=true strictly for own review
        mockMvc.perform(get("/api/v1/movies/550/reviews")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, alice.accessCookie())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviews.items[0].isOwner").value(false))
                .andExpect(jsonPath("$.reviews.items[1].isOwner").value(true));
    }

    @Test
    void createValidatesRatingLengthAnonymousCsrfAndDuplicates_TC041_TC042() throws Exception {
        MvcResult anonCsrf = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String csrf = extractCookie(anonCsrf.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        // Anonymous POST with CSRF returns 401
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(new Cookie("XSRF-TOKEN", csrf))
                        .header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"Great\"}"))
                .andExpect(status().isUnauthorized());

        UserSession alice = registerAndLogin("creator@example.com", "Creator");

        // Missing CSRF returns 403
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, alice.accessCookie()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"Great\"}"))
                .andExpect(status().isForbidden());

        // Rating bounds (0 / 6) & content > 2000 chars rejected with 400
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(alice.cookies())
                        .header("X-CSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":0,\"content\":\"Bad rating\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(alice.cookies())
                        .header("X-CSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":6,\"content\":\"Too high\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        String tooLong = "x".repeat(2001);
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(alice.cookies())
                        .header("X-CSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // TC-041: Valid POST persists in PostgreSQL & returns 201 with isOwner=true
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(alice.cookies())
                        .header("X-CSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"  Sharp noir thriller  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.content").value("Sharp noir thriller"))
                .andExpect(jsonPath("$.isOwner").value(true));

        assertThat(reviewRepository.count()).isEqualTo(1L);

        // Duplicate review on same movie -> 409 Conflict
        mockMvc.perform(post("/api/v1/movies/550/reviews")
                        .cookie(alice.cookies())
                        .header("X-CSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":3,\"content\":\"Second try\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
        assertThat(reviewRepository.count()).isEqualTo(1L);
    }

    @Test
    void ownerEditDeleteAndNonOwnerForbiddenChecksPersistInPostgres_TC043_TC044_TC045()
            throws Exception {
        UserSession owner = registerAndLogin("owner.rev@example.com", "OwnerRev");
        UserSession stranger = registerAndLogin("stranger.rev@example.com", "StrangerRev");

        String reviewId = createReview(owner, 550L, 4, "Good watch");
        ReviewEntity before = reviewRepository.findById(UUID.fromString(reviewId)).orElseThrow();

        // TC-045: Non-owner PATCH & DELETE return 403 Forbidden and leave DB intact
        mockMvc.perform(patch("/api/v1/reviews/" + reviewId)
                        .cookie(stranger.cookies())
                        .header("X-CSRF-TOKEN", stranger.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":1,\"content\":\"Vandalized\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/reviews/" + reviewId)
                        .cookie(stranger.cookies())
                        .header("X-CSRF-TOKEN", stranger.csrfToken()))
                .andExpect(status().isForbidden());

        ReviewEntity unchanged = reviewRepository.findById(UUID.fromString(reviewId)).orElseThrow();
        assertThat(unchanged.getRating()).isEqualTo((short) 4);
        assertThat(unchanged.getContent()).isEqualTo("Good watch");

        Thread.sleep(15);

        // TC-043: Owner PATCH updates rating/content and updatedAt >= createdAt
        mockMvc.perform(patch("/api/v1/reviews/" + reviewId)
                        .cookie(owner.cookies())
                        .header("X-CSRF-TOKEN", owner.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"Updated classic\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.content").value("Updated classic"))
                .andExpect(jsonPath("$.isOwner").value(true));

        ReviewEntity updated = reviewRepository.findById(UUID.fromString(reviewId)).orElseThrow();
        assertThat(updated.getRating()).isEqualTo((short) 5);
        assertThat(updated.getContent()).isEqualTo("Updated classic");
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(before.getCreatedAt());

        // TC-044: Owner DELETE removes row and returns 204
        mockMvc.perform(delete("/api/v1/reviews/" + reviewId)
                        .cookie(owner.cookies())
                        .header("X-CSRF-TOKEN", owner.csrfToken()))
                .andExpect(status().isNoContent());

        assertThat(reviewRepository.findById(UUID.fromString(reviewId))).isEmpty();
    }

    private String createReview(UserSession session, long tmdbMovieId, int rating, String content)
            throws Exception {
        MvcResult res =
                mockMvc.perform(post("/api/v1/movies/" + tmdbMovieId + "/reviews")
                                .cookie(session.cookies())
                                .header("X-CSRF-TOKEN", session.csrfToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"rating":%d,"content":"%s"}
                                        """
                                                .formatted(rating, content)))
                        .andExpect(status().isCreated())
                        .andReturn();
        return JsonPath.read(res.getResponse().getContentAsString(), "$.id");
    }

    private void stubMovie(long id, String title) {
        wireMock.stubFor(
                WireMock.get(urlPathEqualTo("/movie/" + id))
                        .willReturn(
                                aResponse()
                                        .withStatus(200)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody(
                                                """
                                                {
                                                  "id": %d,
                                                  "title": "%s",
                                                  "overview": "Overview",
                                                  "release_date": "1999-10-15",
                                                  "genres": [],
                                                  "credits": { "cast": [] },
                                                  "videos": { "results": [] }
                                                }
                                                """
                                                        .formatted(id, title))));
    }

    private UserSession registerAndLogin(String email, String displayName) throws Exception {
        MvcResult csrfRes =
                mockMvc.perform(get("/api/v1/auth/csrf"))
                        .andExpect(status().isNoContent())
                        .andReturn();
        String csrf =
                extractCookie(csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {"email":"%s","displayName":"%s","password":"Password123!"}
                                """
                                        .formatted(email, displayName)))
                .andExpect(status().isCreated());

        MvcResult loginRes =
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"email\":\"%s\",\"password\":\"Password123!\"}"
                                                .formatted(email)))
                        .andExpect(status().isOk())
                        .andReturn();

        String access =
                extractCookie(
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
