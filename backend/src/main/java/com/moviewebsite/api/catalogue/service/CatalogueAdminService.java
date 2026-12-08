package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.admin.error.AdminConflictException;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import com.moviewebsite.api.audit.service.AuditLogService;
import com.moviewebsite.api.catalogue.domain.CatalogueGenre;
import com.moviewebsite.api.catalogue.domain.CatalogueImageDataEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.catalogue.domain.ImageKind;
import com.moviewebsite.api.catalogue.dto.AdminMovieDto;
import com.moviewebsite.api.catalogue.dto.AdminMovieListItemDto;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieCreateRequest;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieDetails;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieUpdateRequest;
import com.moviewebsite.api.catalogue.dto.DeleteCatalogueMovieRequest;
import com.moviewebsite.api.catalogue.dto.UpdateCatalogueMovieStatusRequest;
import com.moviewebsite.api.catalogue.error.CatalogueFieldException;
import com.moviewebsite.api.catalogue.error.CatalogueImageNotFoundException;
import com.moviewebsite.api.catalogue.error.CatalogueMovieNotFoundException;
import com.moviewebsite.api.catalogue.repository.CatalogueImageDataRepository;
import com.moviewebsite.api.catalogue.repository.CatalogueMovieImageRepository;
import com.moviewebsite.api.catalogue.repository.CatalogueMovieRepository;
import com.moviewebsite.api.catalogue.service.ImageSanitizer.SanitizedImage;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.common.util.LikePatterns;
import com.moviewebsite.api.common.web.PageParams;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin catalogue management (FR-030–FR-036, SPEC-007 §2.4–§2.6). Every change and its audit entry
 * share one transaction; the image decode runs before that transaction so no row lock is held while
 * decoding.
 */
@Service
public class CatalogueAdminService {

    private static final int MAX_QUERY_LENGTH = 100;
    private static final int MAX_CREDIT_LENGTH = 200;

    private final CatalogueMovieRepository movies;
    private final CatalogueMovieImageRepository images;
    private final CatalogueImageDataRepository imageData;
    private final AuditLogService audit;

    public CatalogueAdminService(
            CatalogueMovieRepository movies,
            CatalogueMovieImageRepository images,
            CatalogueImageDataRepository imageData,
            AuditLogService audit) {
        this.movies = movies;
        this.images = images;
        this.imageData = imageData;
        this.audit = audit;
    }

    // ---- FR-031 -------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PagedResponse<AdminMovieListItemDto> list(String q, CatalogueMovieStatus status, int page, int size) {
        String pattern = null;
        if (q != null && !q.isBlank()) {
            String trimmed = q.trim();
            if (trimmed.length() > MAX_QUERY_LENGTH) {
                throw new InvalidMovieRequestException(
                        "VALIDATION_ERROR", "q must not exceed " + MAX_QUERY_LENGTH + " characters");
            }
            pattern = LikePatterns.containsIgnoreCase(trimmed);
        }
        Page<CatalogueMovieEntity> result = movies.adminSearch(pattern, status, PageParams.of(page, size));
        Set<UUID> withPoster = images.findByMovieIdIn(result.getContent().stream().map(CatalogueMovieEntity::getId).toList())
                .stream()
                .filter(i -> i.getKind() == ImageKind.POSTER)
                .map(CatalogueMovieImageEntity::getMovieId)
                .collect(Collectors.toSet());
        return new PagedResponse<>(
                result.getContent().stream().map(m -> AdminMovieListItemDto.from(m, withPoster.contains(m.getId()))).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AdminMovieDto get(UUID id) {
        return toDto(movies.findById(id).orElseThrow(CatalogueMovieNotFoundException::new));
    }

    // ---- FR-030 -------------------------------------------------------------------------------

    @Transactional
    public AdminMovieDto create(UUID actorId, CatalogueMovieCreateRequest request) {
        Instant now = Instant.now();
        CatalogueMovieEntity movie = new CatalogueMovieEntity(UUID.randomUUID(), actorId, now);
        applyDetails(movie, request);
        movie = movies.saveAndFlush(movie); // persists: the entity reports isNew() (Persistable)
        audit.record(actorId, AuditAction.MOVIE_CREATED, AuditTargetType.MOVIE, movie.getId(),
                request.reason(), null, CatalogueMovieStatus.DRAFT.name());
        return toDto(movie);
    }

    // ---- FR-032, FR-034 -----------------------------------------------------------------------

    @Transactional
    public AdminMovieDto update(UUID actorId, UUID id, CatalogueMovieUpdateRequest request) {
        CatalogueMovieEntity movie = lock(id);
        requireVersion(movie, request.version());
        List<String> changed = applyDetails(movie, request);
        if (changed.isEmpty()) {
            return toDto(movie); // OQ-FRD-029: no save, no audit, version unchanged
        }
        movie.touch(actorId, Instant.now());
        movie = movies.saveAndFlush(movie);
        String status = movie.getStatus().name();
        audit.record(actorId, AuditAction.MOVIE_UPDATED, AuditTargetType.MOVIE, id,
                request.reason(), status, status, changed);
        return toDto(movie);
    }

    /**
     * Copies validated fields onto the entry and returns the names of the fields that changed, in
     * the fixed order of SPEC-007 §2.4.
     */
    private List<String> applyDetails(CatalogueMovieEntity movie, CatalogueMovieDetails details) {
        Set<CatalogueGenre> genres = new HashSet<>(details.genres());
        if (genres.size() != details.genres().size() || genres.contains(null)) {
            throw new CatalogueFieldException("genres", "genres must not contain duplicates");
        }
        String trailerKey = YouTubeLinkParser.parse(details.trailerUrl()).orElse(null);

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(movie.getTitle(), details.title())) {
            movie.setTitle(details.title());
            changed.add("title");
        }
        if (!Objects.equals(movie.getOverview(), details.overview())) {
            movie.setOverview(details.overview());
            changed.add("overview");
        }
        if (!Objects.equals(movie.getReleaseDate(), details.releaseDate())) {
            movie.setReleaseDate(details.releaseDate());
            changed.add("releaseDate");
        }
        if (!Objects.equals(movie.getRuntimeMinutes(), details.runtimeMinutes())) {
            movie.setRuntimeMinutes(details.runtimeMinutes());
            changed.add("runtimeMinutes");
        }
        Set<CatalogueGenre> current = movie.getGenresInOrder().isEmpty()
                ? EnumSet.noneOf(CatalogueGenre.class) : EnumSet.copyOf(movie.getGenresInOrder());
        if (!current.equals(genres)) {
            movie.replaceGenres(genres);
            changed.add("genres");
        }
        if (!Objects.equals(movie.getTrailerYoutubeKey(), trailerKey)) {
            movie.setTrailerYoutubeKey(trailerKey);
            changed.add("trailer");
        }
        return changed;
    }

    // ---- FR-033 -------------------------------------------------------------------------------

    /**
     * SPEC-007 §2.6 step 7: stores an already sanitized image in one transaction. Locks the entry,
     * replaces any image of the same kind (its URL then returns 404), bumps the version and audits.
     * Called by {@link CatalogueImageUploader}, which runs all checks and the decode first.
     */
    @Transactional
    public AdminMovieDto storeImage(UUID actorId, UUID id, ImageKind kind, SanitizedImage clean, String credit) {
        CatalogueMovieEntity movie = lock(id);
        Instant now = Instant.now();
        images.findByMovieIdAndKind(id, kind).ifPresent(old -> images.deleteImage(old.getId()));
        CatalogueMovieImageEntity image = new CatalogueMovieImageEntity(
                UUID.randomUUID(), id, kind, clean.contentType(), clean.width(), clean.height(),
                clean.bytes().length, credit, actorId, now);
        images.saveAndFlush(image);
        imageData.saveAndFlush(new CatalogueImageDataEntity(image.getId(), clean.bytes()));
        return finishImageChange(actorId, movie, kind, now);
    }

    @Transactional(readOnly = true)
    public boolean exists(UUID id) {
        return movies.existsById(id);
    }

    @Transactional
    public AdminMovieDto removeImage(UUID actorId, UUID id, ImageKind kind) {
        CatalogueMovieEntity movie = lock(id);
        CatalogueMovieImageEntity image =
                images.findByMovieIdAndKind(id, kind).orElseThrow(CatalogueImageNotFoundException::new);
        if (kind == ImageKind.POSTER && movie.getStatus() == CatalogueMovieStatus.PUBLISHED) {
            throw new AdminConflictException(
                    "POSTER_REQUIRED_WHILE_PUBLISHED", "A published movie must keep its poster; archive it first");
        }
        images.deleteImage(image.getId());
        return finishImageChange(actorId, movie, kind, Instant.now());
    }

    private AdminMovieDto finishImageChange(UUID actorId, CatalogueMovieEntity movie, ImageKind kind, Instant now) {
        movie.touch(actorId, now); // SPEC-007 A-3: image changes bump the version
        CatalogueMovieEntity saved = movies.saveAndFlush(movie);
        String status = saved.getStatus().name();
        audit.record(actorId, AuditAction.MOVIE_UPDATED, AuditTargetType.MOVIE, saved.getId(),
                null, status, status, List.of(kind.fieldName()));
        return toDto(saved);
    }

    // ---- FR-035 -------------------------------------------------------------------------------

    @Transactional
    public AdminMovieDto changeStatus(UUID actorId, UUID id, UpdateCatalogueMovieStatusRequest request) {
        CatalogueMovieEntity movie = lock(id);
        requireVersion(movie, request.version());
        CatalogueMovieStatus before = movie.getStatus();
        CatalogueMovieStatus target = request.status();
        if (before == target) {
            throw new AdminConflictException("MOVIE_STATUS_UNCHANGED", "The movie already has this status");
        }
        if (!before.canChangeTo(target)) {
            throw new AdminConflictException(
                    "MOVIE_STATUS_TRANSITION_NOT_ALLOWED", "This status change is not allowed");
        }
        if (target == CatalogueMovieStatus.PUBLISHED && images.findByMovieIdAndKind(id, ImageKind.POSTER).isEmpty()) {
            throw new AdminConflictException("MOVIE_POSTER_REQUIRED", "Add a poster before publishing");
        }
        Instant now = Instant.now();
        movie.changeStatus(target, now);
        movie.touch(actorId, now);
        movie = movies.saveAndFlush(movie);
        AuditAction action = target == CatalogueMovieStatus.ARCHIVED ? AuditAction.MOVIE_ARCHIVED
                : before == CatalogueMovieStatus.DRAFT ? AuditAction.MOVIE_PUBLISHED : AuditAction.MOVIE_RESTORED;
        audit.record(actorId, action, AuditTargetType.MOVIE, id, request.reason(), before.name(), target.name());
        return toDto(movie);
    }

    // ---- FR-036 -------------------------------------------------------------------------------

    @Transactional
    public void delete(UUID actorId, UUID id, DeleteCatalogueMovieRequest request) {
        CatalogueMovieEntity movie = lock(id);
        if (movie.getStatus() != CatalogueMovieStatus.DRAFT || movie.getFirstPublishedAt() != null) {
            throw new AdminConflictException(
                    "MOVIE_NOT_DELETABLE", "Only drafts that were never published can be deleted; archive it instead");
        }
        movies.delete(movie); // genres, images and bytes go by ON DELETE CASCADE
        movies.flush();
        audit.record(actorId, AuditAction.MOVIE_DELETED, AuditTargetType.MOVIE, id,
                request.reason(), CatalogueMovieStatus.DRAFT.name(), null);
    }

    // ---- helpers ------------------------------------------------------------------------------

    private CatalogueMovieEntity lock(UUID id) {
        return movies.findByIdForUpdate(id).orElseThrow(CatalogueMovieNotFoundException::new);
    }

    private static void requireVersion(CatalogueMovieEntity movie, Long expected) {
        if (expected == null || movie.getVersion() != expected) {
            throw new AdminConflictException(
                    "MOVIE_VERSION_CONFLICT", "Someone else changed this movie. Reload to see the latest version.");
        }
    }

    private AdminMovieDto toDto(CatalogueMovieEntity movie) {
        Map<ImageKind, CatalogueMovieImageEntity> byKind = images.findByMovieIdIn(List.of(movie.getId())).stream()
                .collect(Collectors.toMap(CatalogueMovieImageEntity::getKind, Function.identity()));
        return AdminMovieDto.from(movie, byKind.get(ImageKind.POSTER), byKind.get(ImageKind.BACKDROP));
    }
}
