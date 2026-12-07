package com.moviewebsite.api.movie.client;

import com.moviewebsite.api.config.TmdbProperties;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbGenreListResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieDetailResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbPageResponse;
import com.moviewebsite.api.movie.dto.CollectionType;
import com.moviewebsite.api.movie.dto.DiscoverSortBy;
import com.moviewebsite.api.movie.error.MovieNotFoundException;
import com.moviewebsite.api.movie.error.UpstreamProviderException;
import com.moviewebsite.api.movie.error.UpstreamRateLimitException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

/**
 * {@link RestClient}-backed TMDB HTTP adapter.
 * Ensures timeouts, safe error mapping, and zero API key leakage in logs or client errors.
 */
@Component
public class RestClientTmdbClient implements TmdbClient {

    private static final Logger log = LoggerFactory.getLogger(RestClientTmdbClient.class);
    private static final String PLACEHOLDER_KEY = "replace_with_your_tmdb_v3_api_key";

    private final RestClient restClient;
    private final TmdbProperties properties;

    public RestClientTmdbClient(TmdbProperties properties) {
        this.properties = properties;
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.connectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));

        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public TmdbPageResponse fetchCollection(CollectionType type, int page) {
        return executeGet(
                "collection:" + type.slug(),
                null,
                () -> restClient.get()
                        .uri(uriBuilder -> withAuth(uriBuilder.path(type.tmdbPath()))
                                .queryParam("page", page)
                                .queryParam("language", "en-US")
                                .build())
                        .retrieve()
                        .body(TmdbPageResponse.class));
    }

    @Override
    public TmdbPageResponse searchMovies(String query, Integer year, int page) {
        return executeGet(
                "search",
                null,
                () -> restClient.get()
                        .uri(uriBuilder -> {
                            UriBuilder builder = withAuth(uriBuilder.path("/search/movie"))
                                    .queryParam("query", query)
                                    .queryParam("include_adult", false)
                                    .queryParam("language", "en-US")
                                    .queryParam("page", page);
                            if (year != null) {
                                builder.queryParam("primary_release_year", year);
                            }
                            return builder.build();
                        })
                        .retrieve()
                        .body(TmdbPageResponse.class));
    }

    @Override
    public TmdbGenreListResponse fetchGenres() {
        return executeGet(
                "genres",
                null,
                () -> restClient.get()
                        .uri(uriBuilder -> withAuth(uriBuilder.path("/genre/movie/list"))
                                .queryParam("language", "en-US")
                                .build())
                        .retrieve()
                        .body(TmdbGenreListResponse.class));
    }

    @Override
    public TmdbPageResponse discoverMovies(
            Integer genreId, Integer year, DiscoverSortBy sortBy, int page) {
        return executeGet(
                "discover",
                null,
                () -> restClient.get()
                        .uri(uriBuilder -> {
                            UriBuilder builder = withAuth(uriBuilder.path("/discover/movie"))
                                    .queryParam("include_adult", false)
                                    .queryParam("language", "en-US")
                                    .queryParam("sort_by", sortBy.value())
                                    .queryParam("page", page);
                            if (genreId != null) {
                                builder.queryParam("with_genres", genreId);
                            }
                            if (year != null) {
                                builder.queryParam("primary_release_year", year);
                            }
                            if (sortBy == DiscoverSortBy.VOTE_AVERAGE_DESC) {
                                builder.queryParam("vote_count.gte", 50);
                            }
                            return builder.build();
                        })
                        .retrieve()
                        .body(TmdbPageResponse.class));
    }

    @Override
    public TmdbMovieDetailResponse fetchMovieDetail(long tmdbMovieId) {
        return executeGet(
                "movie-detail",
                tmdbMovieId,
                () -> restClient.get()
                        .uri(uriBuilder -> withAuth(uriBuilder.path("/movie/{id}"))
                                .queryParam("append_to_response", "credits,videos")
                                .queryParam("language", "en-US")
                                .build(tmdbMovieId))
                        .retrieve()
                        .body(TmdbMovieDetailResponse.class));
    }

    private UriBuilder withAuth(UriBuilder builder) {
        return builder.queryParam("api_key", requireConfiguredApiKey());
    }

    private String requireConfiguredApiKey() {
        String key = properties.apiKey();
        if (key == null || key.isBlank() || PLACEHOLDER_KEY.equals(key.trim())) {
            throw new UpstreamProviderException("Movie catalogue temporarily unavailable");
        }
        return key.trim();
    }

    private <T> T executeGet(String operation, Long movieId, Supplier<T> supplier) {
        try {
            T body = supplier.get();
            if (body == null) {
                log.warn("TMDB returned empty body for operation={}", operation);
                throw new UpstreamProviderException("Movie catalogue temporarily unavailable");
            }
            return body;
        } catch (HttpClientErrorException.NotFound ex) {
            if (movieId != null) {
                throw new MovieNotFoundException(movieId);
            }
            log.warn("TMDB 404 for operation={}", operation);
            throw new UpstreamProviderException("Movie catalogue temporarily unavailable");
        } catch (HttpClientErrorException.TooManyRequests ex) {
            Long retryAfter = parseRetryAfterSeconds(ex.getResponseHeaders());
            log.warn("TMDB 429 rate limit for operation={}", operation);
            throw new UpstreamRateLimitException(retryAfter);
        } catch (HttpStatusCodeException ex) {
            // Log only status code and operation name; never log exception message containing query params.
            log.warn("TMDB HTTP {} error for operation={}", ex.getStatusCode().value(), operation);
            throw new UpstreamProviderException("Movie catalogue temporarily unavailable");
        } catch (RestClientException ex) {
            // Do not log ex.getMessage() because RestClientException may include URL with api_key.
            log.warn("TMDB client error for operation={}: {}", operation, ex.getClass().getSimpleName());
            throw new UpstreamProviderException("Movie catalogue temporarily unavailable");
        }
    }

    private Long parseRetryAfterSeconds(HttpHeaders headers) {
        return Optional.ofNullable(headers)
                .map(h -> h.getFirst(HttpHeaders.RETRY_AFTER))
                .map(val -> {
                    try {
                        return Long.parseLong(val.trim());
                    } catch (NumberFormatException ignored) {
                        return null;
                    }
                })
                .orElse(null);
    }
}
