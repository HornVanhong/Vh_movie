package com.moviewebsite.api.movie.service;

import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.config.CacheConfig;
import com.moviewebsite.api.movie.client.TmdbClient;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbCastMember;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbGenre;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbGenreListResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieDetailResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieResult;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbPageResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbVideoResult;
import com.moviewebsite.api.movie.dto.CastMemberDto;
import com.moviewebsite.api.movie.dto.CollectionType;
import com.moviewebsite.api.movie.dto.DiscoverSortBy;
import com.moviewebsite.api.movie.dto.GenreDto;
import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.dto.MovieSummaryDto;
import com.moviewebsite.api.movie.dto.VideoDto;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.movie.error.MovieNotFoundException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/** Validates movie queries, coordinates short-TTL caching, and maps untrusted TMDB payloads to DTOs. */
@Service
public class MovieService {

    private static final int MAX_QUERY_LENGTH = 100;
    private static final int MIN_PAGE = 1;
    private static final int MAX_PAGE = 500;
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEAR = 2100;
    private static final int MAX_CAST_SIZE = 12;
    private static final Pattern SAFE_YOUTUBE_KEY = Pattern.compile("^[A-Za-z0-9_-]{6,20}$");

    private final TmdbClient tmdbClient;

    public MovieService(TmdbClient tmdbClient) {
        this.tmdbClient = tmdbClient;
    }

    @Cacheable(
            cacheNames = CacheConfig.CACHE_COLLECTIONS,
            key = "#collection.slug() + ':' + #page")
    public PagedResponse<MovieSummaryDto> getCollection(CollectionType collection, int page) {
        validatePage(page);
        TmdbPageResponse response = tmdbClient.fetchCollection(collection, page);
        return toPagedSummary(response, page);
    }

    @Cacheable(
            cacheNames = CacheConfig.CACHE_SEARCH,
            key = "#query.trim().toLowerCase(T(java.util.Locale).ROOT) + ':' + (#year != null ? #year : 'all') + ':' + #page")
    public PagedResponse<MovieSummaryDto> searchMovies(String query, Integer year, int page) {
        String normalized = normalizeSearchQuery(query);
        validateOptionalYear(year);
        validatePage(page);
        TmdbPageResponse response = tmdbClient.searchMovies(normalized, year, page);
        return toPagedSummary(response, page);
    }

    @Cacheable(cacheNames = CacheConfig.CACHE_GENRES, key = "'all'")
    public List<GenreDto> getGenres() {
        TmdbGenreListResponse response = tmdbClient.fetchGenres();
        if (response.genres() == null) {
            return List.of();
        }
        return response.genres().stream()
                .filter(g -> g != null && g.id() != null && g.name() != null && !g.name().isBlank())
                .map(g -> new GenreDto(g.id(), g.name().trim()))
                .toList();
    }

    @Cacheable(
            cacheNames = CacheConfig.CACHE_DISCOVER,
            key = "(#genreId != null ? #genreId : 'all') + ':' + (#year != null ? #year : 'all') + ':' + #sortBy.value() + ':' + #page")
    public PagedResponse<MovieSummaryDto> discoverMovies(
            Integer genreId, Integer year, DiscoverSortBy sortBy, int page) {
        if (genreId != null && genreId < 1) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "genreId must be positive");
        }
        validateOptionalYear(year);
        validatePage(page);
        TmdbPageResponse response = tmdbClient.discoverMovies(genreId, year, sortBy, page);
        return toPagedSummary(response, page);
    }

    @Cacheable(cacheNames = CacheConfig.CACHE_DETAILS, key = "#tmdbMovieId")
    public MovieDetailDto getMovieDetail(long tmdbMovieId) {
        if (tmdbMovieId < 1) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "tmdbMovieId must be positive");
        }
        TmdbMovieDetailResponse detail = tmdbClient.fetchMovieDetail(tmdbMovieId);
        if (detail.id() == null || detail.title() == null || detail.title().isBlank()) {
            throw new MovieNotFoundException(tmdbMovieId);
        }
        return mapDetail(detail);
    }

    public String normalizeSearchQuery(String query) {
        if (query == null || query.trim().isEmpty()) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "Search query must not be blank");
        }
        String trimmed = query.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "Search query must not exceed 100 characters");
        }
        return trimmed;
    }

    private void validatePage(int page) {
        if (page < MIN_PAGE || page > MAX_PAGE) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "page must be between 1 and 500");
        }
    }

    private void validateOptionalYear(Integer year) {
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "year must be between 1888 and 2100");
        }
    }

    private PagedResponse<MovieSummaryDto> toPagedSummary(TmdbPageResponse response, int requestedPage) {
        List<MovieSummaryDto> items = response.results() == null
                ? List.of()
                : response.results().stream()
                        .filter(Objects::nonNull)
                        .filter(m -> m.id() != null && m.id() > 0 && m.title() != null && !m.title().isBlank())
                        .map(this::mapSummary)
                        .toList();

        int currentPage = response.page() != null && response.page() > 0 ? response.page() : requestedPage;
        int totalPages = response.totalPages() != null && response.totalPages() >= 0
                ? Math.min(response.totalPages(), MAX_PAGE)
                : 0;
        long totalItems = response.totalResults() != null && response.totalResults() >= 0
                ? response.totalResults()
                : items.size();

        return new PagedResponse<>(items, currentPage, items.size(), totalItems, totalPages);
    }

    private MovieSummaryDto mapSummary(TmdbMovieResult raw) {
        List<Integer> genreIds = raw.genreIds() == null
                ? List.of()
                : raw.genreIds().stream().filter(Objects::nonNull).toList();
        return new MovieSummaryDto(
                raw.id(),
                raw.title().trim(),
                emptyToNull(raw.overview()),
                emptyToNull(raw.posterPath()),
                emptyToNull(raw.backdropPath()),
                emptyToNull(raw.releaseDate()),
                raw.voteAverage(),
                genreIds);
    }

    private MovieDetailDto mapDetail(TmdbMovieDetailResponse raw) {
        List<GenreDto> genres = raw.genres() == null
                ? List.of()
                : raw.genres().stream()
                        .filter(g -> g != null && g.id() != null && g.name() != null && !g.name().isBlank())
                        .map(this::mapGenre)
                        .toList();

        List<CastMemberDto> cast = (raw.credits() == null || raw.credits().cast() == null)
                ? List.of()
                : raw.credits().cast().stream()
                        .filter(c -> c != null && c.id() != null && c.name() != null && !c.name().isBlank())
                        .sorted(Comparator.comparing(
                                TmdbCastMember::order, Comparator.nullsLast(Integer::compareTo)))
                        .limit(MAX_CAST_SIZE)
                        .map(c -> new CastMemberDto(
                                c.id(),
                                c.name().trim(),
                                emptyToNull(c.character()),
                                emptyToNull(c.profilePath())))
                        .toList();

        List<VideoDto> videos = (raw.videos() == null || raw.videos().results() == null)
                ? List.of()
                : raw.videos().results().stream()
                        .filter(this::isSafeTrailerOrTeaser)
                        .sorted(Comparator
                                .comparing((TmdbVideoResult v) -> !Boolean.TRUE.equals(v.official()))
                                .thenComparing(v -> !"Trailer".equalsIgnoreCase(v.type())))
                        .map(v -> new VideoDto(
                                v.id() != null ? v.id() : v.key(),
                                v.name() != null && !v.name().isBlank() ? v.name().trim() : "Trailer",
                                "YouTube",
                                v.key().trim(),
                                v.type().trim(),
                                Boolean.TRUE.equals(v.official())))
                        .toList();

        return new MovieDetailDto(
                raw.id(),
                raw.title().trim(),
                emptyToNull(raw.tagline()),
                emptyToNull(raw.overview()),
                emptyToNull(raw.posterPath()),
                emptyToNull(raw.backdropPath()),
                emptyToNull(raw.releaseDate()),
                raw.runtime(),
                raw.voteAverage(),
                raw.voteCount(),
                genres,
                cast,
                videos);
    }

    private GenreDto mapGenre(TmdbGenre genre) {
        return new GenreDto(genre.id(), genre.name().trim());
    }

    private boolean isSafeTrailerOrTeaser(TmdbVideoResult video) {
        if (video == null || video.site() == null || video.type() == null || video.key() == null) {
            return false;
        }
        boolean youtube = "YouTube".equalsIgnoreCase(video.site().trim());
        String typeLower = video.type().trim().toLowerCase(Locale.ROOT);
        boolean allowedType = "trailer".equals(typeLower) || "teaser".equals(typeLower);
        boolean validKey = SAFE_YOUTUBE_KEY.matcher(video.key().trim()).matches();
        return youtube && allowedType && validKey;
    }

    private String emptyToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
