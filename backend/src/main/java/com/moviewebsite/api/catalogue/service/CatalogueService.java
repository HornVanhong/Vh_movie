package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.catalogue.domain.ImageKind;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieDto;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieListResponse;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieSummaryDto;
import com.moviewebsite.api.catalogue.error.CatalogueImageNotFoundException;
import com.moviewebsite.api.catalogue.error.CatalogueMovieNotFoundException;
import com.moviewebsite.api.catalogue.repository.CatalogueImageDataRepository;
import com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository;
import com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository.ServingView;
import com.moviewebsite.api.catalogue.repository.CatalogueMovieRepository;
import com.moviewebsite.api.common.util.LikePatterns;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public catalogue reads (FR-037–FR-039, FR-043) and the "is this entry visible" check that watchlist
 * and review code reuse (FR-040–FR-042). Only {@code PUBLISHED} entries are ever visible to the public.
 */
@Service
@Transactional(readOnly = true)
public class CatalogueService {

    public static final int MAX_LIMIT = 20;
    private static final int MAX_QUERY_LENGTH = 100;
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEAR = 2100;

    /** Image bytes plus whether the owning entry is public (decides the cache policy). */
    public record ServedImage(byte[] bytes, String contentType, boolean publiclyVisible) {}

    private final CatalogueMovieRepository movies;
    private final CatalogueMovieImageRepository images;
    private final CatalogueImageDataRepository imageData;

    public CatalogueService(
            CatalogueMovieRepository movies,
            CatalogueMovieImageRepository images,
            CatalogueImageDataRepository imageData) {
        this.movies = movies;
        this.images = images;
        this.imageData = imageData;
    }

    public CatalogueMovieDto getPublished(UUID id) {
        CatalogueMovieEntity movie = requirePublished(id);
        Map<ImageKind, CatalogueMovieImageEntity> byKind = imagesOf(List.of(id)).getOrDefault(id, Map.of());
        return CatalogueMovieDto.from(movie, byKind.get(ImageKind.POSTER), byKind.get(ImageKind.BACKDROP));
    }

    /** The entry if it is {@code PUBLISHED}; otherwise the same 404 as an unknown ID (FR-042). */
    public CatalogueMovieEntity requirePublished(UUID id) {
        return movies.findById(id)
                .filter(m -> m.getStatus() == CatalogueMovieStatus.PUBLISHED)
                .orElseThrow(CatalogueMovieNotFoundException::new);
    }

    /** True only for an existing {@code PUBLISHED} entry (FR-042 checks on reviews). */
    public boolean isPublished(UUID id) {
        return movies.findStatusById(id).map(s -> s == CatalogueMovieStatus.PUBLISHED).orElse(false);
    }

    /** Card data of the given entries that are {@code PUBLISHED}, by ID (watchlist rows, FR-040). */
    public Map<UUID, CatalogueMovieSummaryDto> publishedSummaries(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<CatalogueMovieEntity> published = movies.findAllById(ids).stream()
                .filter(m -> m.getStatus() == CatalogueMovieStatus.PUBLISHED)
                .toList();
        return summaries(published).stream()
                .collect(Collectors.toMap(CatalogueMovieSummaryDto::id, Function.identity()));
    }

    /** Entries of any status by ID (admin moderation view, FR-022). */
    public Map<UUID, CatalogueMovieEntity> entries(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return movies.findAllById(ids).stream()
                .collect(Collectors.toMap(CatalogueMovieEntity::getId, Function.identity()));
    }

    /** Dashboard counts (FR-018 amended); a status with no entries counts as zero. */
    public Map<CatalogueMovieStatus, Long> countsByStatus() {
        Map<CatalogueMovieStatus, Long> counts = new java.util.EnumMap<>(CatalogueMovieStatus.class);
        for (CatalogueMovieStatus status : CatalogueMovieStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : movies.countByStatus()) {
            counts.put((CatalogueMovieStatus) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    /** {@code query == null}: homepage list. Otherwise the search block (SPEC-007 §2.9). */
    public CatalogueMovieListResponse list(String query, Integer year, int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw invalid("limit must be between 1 and " + MAX_LIMIT);
        }
        PageRequest page = PageRequest.of(0, limit);
        List<CatalogueMovieEntity> found;
        if (query == null) {
            if (year != null) {
                throw invalid("year requires query");
            }
            found = movies.findPublished(page);
        } else {
            String trimmed = query.trim();
            if (trimmed.isEmpty() || trimmed.length() > MAX_QUERY_LENGTH) {
                throw invalid("query must be between 1 and " + MAX_QUERY_LENGTH + " characters");
            }
            String pattern = LikePatterns.containsIgnoreCase(trimmed);
            if (year == null) {
                found = movies.searchPublished(pattern, page);
            } else {
                if (year < MIN_YEAR || year > MAX_YEAR) {
                    throw invalid("year must be between " + MIN_YEAR + " and " + MAX_YEAR);
                }
                found = movies.searchPublishedInYear(pattern, year, page);
            }
        }
        return new CatalogueMovieListResponse(summaries(found));
    }

    /** Card data with each entry's current poster (also used by the watchlist). */
    public List<CatalogueMovieSummaryDto> summaries(List<CatalogueMovieEntity> entries) {
        Map<UUID, Map<ImageKind, CatalogueMovieImageEntity>> byMovie =
                imagesOf(entries.stream().map(CatalogueMovieEntity::getId).toList());
        return entries.stream()
                .map(m -> {
                    CatalogueMovieImageEntity poster = byMovie.getOrDefault(m.getId(), Map.of()).get(ImageKind.POSTER);
                    return CatalogueMovieSummaryDto.from(m, poster == null ? null : poster.getId());
                })
                .toList();
    }

    /**
     * FR-043: an image is served when its entry is {@code PUBLISHED}, or to an admin. Metadata and
     * status are checked first; the bytes are loaded only afterwards.
     */
    public ServedImage image(UUID imageId, boolean callerIsAdmin) {
        ServingView view = images.findServingView(imageId).orElseThrow(CatalogueImageNotFoundException::new);
        boolean published = view.getStatus() == CatalogueMovieStatus.PUBLISHED;
        if (!published && !callerIsAdmin) {
            throw new CatalogueImageNotFoundException();
        }
        byte[] bytes = imageData.findBytes(imageId).orElseThrow(CatalogueImageNotFoundException::new);
        return new ServedImage(bytes, view.getContentType(), published);
    }

    private Map<UUID, Map<ImageKind, CatalogueMovieImageEntity>> imagesOf(Collection<UUID> movieIds) {
        if (movieIds.isEmpty()) {
            return Map.of();
        }
        return images.findByMovieIdIn(movieIds).stream()
                .collect(Collectors.groupingBy(
                        CatalogueMovieImageEntity::getMovieId,
                        Collectors.toMap(CatalogueMovieImageEntity::getKind, Function.identity())));
    }

    private static InvalidMovieRequestException invalid(String message) {
        return new InvalidMovieRequestException("VALIDATION_ERROR", message);
    }
}
