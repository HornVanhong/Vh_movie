package com.moviewebsite.api.auth;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.support.AuthTestClient;
import com.moviewebsite.api.support.AuthTestClient.Session;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
 * TC-078 (FR-021, FR-005, FR-014, NFR-002): a suspended user loses access on the very next
 * request, even while holding an unexpired access token, and public endpoints still work.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class SuspensionEnforcementIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static WireMockServer wireMock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    private AuthTestClient auth;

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
        registry.add("app.tmdb.api-key", () -> "wiremock-suspension-key");
    }

    @BeforeEach
    void resetState() {
        reviewRepository.deleteAllInBatch();
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        wireMock.resetAll();
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/genre/movie/list"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"genres\":[{\"id\":28,\"name\":\"Action\"}]}")));
        auth = new AuthTestClient(mockMvc);
    }

    @Test
    void suspendedUserWithLiveAccessTokenLosesAccessImmediately_TC078() throws Exception {
        Session session = auth.registerAndLogin("suspend.me@example.com", "SuspendMe");
        UserEntity user = userRepository.findByEmail("suspend.me@example.com").orElseThrow();
        Instant now = Instant.now();
        reviewRepository.save(new ReviewEntity(UUID.randomUUID(), user, 550L, (short) 4, "Mine", now, now));

        mockMvc.perform(session.apply(get("/api/v1/users/me"))).andExpect(status().isOk());

        // Suspend directly in the database: the access token is still unexpired.
        user.setStatus(UserStatus.SUSPENDED);
        userRepository.saveAndFlush(user);

        // FR-021: protected endpoint refuses on the next request.
        mockMvc.perform(session.apply(get("/api/v1/users/me")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // FR-014 amendment: refresh refused and both auth cookies cleared.
        MvcResult refresh = mockMvc.perform(session.apply(post("/api/v1/auth/refresh")))
                .andExpect(status().isUnauthorized())
                .andReturn();
        List<String> cleared = refresh.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cleared).anySatisfy(c -> assertThat(c).startsWith("access_token=").contains("Max-Age=0"));
        assertThat(cleared).anySatisfy(c -> assertThat(c).startsWith("refresh_token=").contains("Max-Age=0"));

        // FR-005 amendment: correct password gets the same generic 401 as a wrong one.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(AuthTestClient.loginJson("suspend.me@example.com")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // Public endpoints behave as for an anonymous visitor.
        mockMvc.perform(session.apply(get("/api/v1/movies/genres")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Action"));
        mockMvc.perform(session.apply(get("/api/v1/movies/550/reviews")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviews.items[0].content").value("Mine"))
                .andExpect(jsonPath("$.reviews.items[0].isOwner").value(false));
    }

    @Test
    void deletedUserWithLiveAccessTokenIsTreatedAsAnonymous_TC078() throws Exception {
        Session session = auth.registerAndLogin("gone@example.com", "Gone");
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();

        mockMvc.perform(session.apply(get("/api/v1/users/me")))
                .andExpect(status().isUnauthorized());
    }
}
