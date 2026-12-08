package com.moviewebsite.api.movie;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end Spring Boot + WireMock integration tests for TMDB endpoints, caching, and resilience
 * (TC-009, TC-010, TC-012, TC-014, TC-015, TC-016, TC-017, TC-019, TC-020).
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
class MovieControllerWireMockTest {

    private static final String TEST_API_KEY = "super-secret-wiremock-tmdb-key";
    private static WireMockServer wireMock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CacheManager cacheManager;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private WatchlistRepository watchlistRepository;

    @MockitoBean
    private ReviewRepository reviewRepository;

    @MockitoBean
    private com.moviewebsite.api.audit.repository.AdminAuditRepository adminAuditRepository;

    @MockitoBean
    private com.moviewebsite.api.catalogue.repository.CatalogueMovieRepository catalogueMovieRepository;

    @MockitoBean
    private com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository catalogueMovieImageRepository;

    @MockitoBean
    private com.moviewebsite.api.catalogue.repository.CatalogueImageDataRepository catalogueImageDataRepository;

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
    static void overrideTmdbProps(DynamicPropertyRegistry registry) {
        registry.add("app.tmdb.base-url", () -> wireMock.baseUrl());
        registry.add("app.tmdb.api-key", () -> TEST_API_KEY);
        registry.add("app.tmdb.connect-timeout-ms", () -> "1000");
        registry.add("app.tmdb.read-timeout-ms", () -> "1500");
    }

    @BeforeEach
    void resetState() {
        wireMock.resetAll();
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::clear);
    }

    @Test
    void collectionsReturnPagedSummariesForAllFourTypes_TC009() throws Exception {
        stubPage("/trending/movie/week", 1, "Trending Film");
        stubPage("/movie/popular", 1, "Popular Film");
        stubPage("/movie/top_rated", 1, "Top Rated Film");
        stubPage("/movie/upcoming", 1, "Upcoming Film");

        mockMvc.perform(get("/api/v1/movies/collections/trending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Trending Film"));
        mockMvc.perform(get("/api/v1/movies/collections/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Popular Film"));
        mockMvc.perform(get("/api/v1/movies/collections/top-rated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Top Rated Film"));
        mockMvc.perform(get("/api/v1/movies/collections/upcoming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Upcoming Film"));

        wireMock.verify(getRequestedFor(urlPathEqualTo("/trending/movie/week"))
                .withQueryParam("api_key", equalTo(TEST_API_KEY)));
    }

    @Test
    void invalidCollectionReturns400_TC010() throws Exception {
        mockMvc.perform(get("/api/v1/movies/collections/unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_COLLECTION"));
    }

    @Test
    void searchValidatesQueryAndReturnsResults_TC012() throws Exception {
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/search/movie"))
                .withQueryParam("query", equalTo("Inception"))
                .withQueryParam("primary_release_year", equalTo("2010"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(pageJson(1, "Inception"))));

        mockMvc.perform(get("/api/v1/movies/search")
                        .param("query", "  Inception ")
                        .param("year", "2010"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Inception"));

        mockMvc.perform(get("/api/v1/movies/search").param("query", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/movies/search").param("query", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void genresListReturnsAndCachesWithinTtl_TC014() throws Exception {
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/genre/movie/list"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"genres\":[{\"id\":28,\"name\":\"Action\"},{\"id\":18,\"name\":\"Drama\"}]}")));

        mockMvc.perform(get("/api/v1/movies/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Action"));

        mockMvc.perform(get("/api/v1/movies/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].name").value("Drama"));

        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/genre/movie/list")));
    }

    @Test
    void discoverFiltersAndRejectsUnsupportedSortBy_TC015() throws Exception {
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/discover/movie"))
                .withQueryParam("with_genres", equalTo("28"))
                .withQueryParam("primary_release_year", equalTo("2024"))
                .withQueryParam("sort_by", equalTo("vote_average.desc"))
                .withQueryParam("vote_count.gte", equalTo("50"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(pageJson(1, "Filtered Action"))));

        mockMvc.perform(get("/api/v1/movies/discover")
                        .param("genreId", "28")
                        .param("year", "2024")
                        .param("sortBy", "vote_average.desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Filtered Action"));

        mockMvc.perform(get("/api/v1/movies/discover").param("sortBy", "invalid_sort"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void movieDetailMapsGenresTopCastAndSafeYoutubeTrailers_TC016() throws Exception {
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/550"))
                .withQueryParam("append_to_response", equalTo("credits,videos"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "id": 550,
                                  "title": "Fight Club",
                                  "tagline": "Mischief. Mayhem. Soap.",
                                  "overview": "An insomniac office worker...",
                                  "poster_path": "/poster.jpg",
                                  "backdrop_path": "/backdrop.jpg",
                                  "release_date": "1999-10-15",
                                  "runtime": 139,
                                  "vote_average": 8.4,
                                  "vote_count": 29000,
                                  "genres": [{"id": 18, "name": "Drama"}],
                                  "credits": {
                                    "cast": [
                                      {"id": 287, "name": "Brad Pitt", "character": "Tyler Durden", "profile_path": "/bp.jpg", "order": 1},
                                      {"id": 819, "name": "Edward Norton", "character": "The Narrator", "profile_path": "/en.jpg", "order": 0}
                                    ]
                                  },
                                  "videos": {
                                    "results": [
                                      {"id": "v1", "name": "Unsafe", "site": "Vimeo", "key": "1234567", "type": "Trailer", "official": true},
                                      {"id": "v2", "name": "BadKey", "site": "YouTube", "key": "bad/key?x=1", "type": "Trailer", "official": true},
                                      {"id": "v3", "name": "Official Trailer", "site": "YouTube", "key": "SUXWAEX2jlg", "type": "Trailer", "official": true}
                                    ]
                                  }
                                }
                                """)));

        mockMvc.perform(get("/api/v1/movies/550"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tmdbMovieId").value(550))
                .andExpect(jsonPath("$.runtimeMinutes").value(139))
                .andExpect(jsonPath("$.cast", hasSize(2)))
                .andExpect(jsonPath("$.cast[0].name").value("Edward Norton"))
                .andExpect(jsonPath("$.videos", hasSize(1)))
                .andExpect(jsonPath("$.videos[0].key").value("SUXWAEX2jlg"));
    }

    @Test
    void movieDetailReturns400ForInvalidIdAnd404WhenAbsent_TC017() throws Exception {
        mockMvc.perform(get("/api/v1/movies/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/999999"))
                .willReturn(aResponse().withStatus(404).withBody("{\"status_code\":34}")));

        mockMvc.perform(get("/api/v1/movies/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
    }

    @Test
    void tmdbTimeoutRateLimitServerErrorAndMalformedJsonMapSafelyWithoutSecretLeak_TC019() throws Exception {
        wireMock.stubFor(WireMock.get(urlPathEqualTo("/trending/movie/week"))
                .willReturn(aResponse()
                        .withFixedDelay(2200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(pageJson(1, "Too Slow"))));

        mockMvc.perform(get("/api/v1/movies/collections/trending"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("UPSTREAM_PROVIDER_ERROR"))
                .andExpect(jsonPath("$.message", not(containsString(TEST_API_KEY))));

        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/popular"))
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Retry-After", "30")));

        mockMvc.perform(get("/api/v1/movies/collections/popular"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.code").value("UPSTREAM_RATE_LIMITED"))
                .andExpect(jsonPath("$.message", not(containsString(TEST_API_KEY))));

        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/top_rated"))
                .willReturn(aResponse().withStatus(500).withBody("Internal TMDB Error")));

        mockMvc.perform(get("/api/v1/movies/collections/top-rated"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("UPSTREAM_PROVIDER_ERROR"));

        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/upcoming"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{not-valid-json")));

        mockMvc.perform(get("/api/v1/movies/collections/upcoming"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("UPSTREAM_PROVIDER_ERROR"));
    }

    @Test
    void collectionAndDetailResponsesHitCaffeineCache_TC020() throws Exception {
        stubPage("/movie/popular", 1, "Cached Popular");

        mockMvc.perform(get("/api/v1/movies/collections/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Cached Popular"));
        mockMvc.perform(get("/api/v1/movies/collections/popular"))
                .andExpect(status().isOk());

        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/movie/popular")));

        wireMock.stubFor(WireMock.get(urlPathEqualTo("/movie/101"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":101,\"title\":\"Cached Detail\"}")));

        mockMvc.perform(get("/api/v1/movies/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cached Detail"));
        mockMvc.perform(get("/api/v1/movies/101"))
                .andExpect(status().isOk());

        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/movie/101")));
    }

    private void stubPage(String path, int page, String title) {
        wireMock.stubFor(WireMock.get(urlPathEqualTo(path))
                .withQueryParam("page", equalTo(String.valueOf(page)))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(pageJson(page, title))));
    }

    private String pageJson(int page, String title) {
        return """
                {
                  "page": %d,
                  "results": [
                    {
                      "id": 100,
                      "title": "%s",
                      "overview": "Sample overview",
                      "poster_path": "/sample.jpg",
                      "backdrop_path": "/bg.jpg",
                      "release_date": "2025-01-01",
                      "vote_average": 7.8,
                      "genre_ids": [28, 18]
                    }
                  ],
                  "total_pages": 5,
                  "total_results": 100
                }
                """.formatted(page, title);
    }
}
