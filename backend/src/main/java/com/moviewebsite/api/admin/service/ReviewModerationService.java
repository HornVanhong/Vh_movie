package com.moviewebsite.api.admin.service;

import java.util.stream.Collectors;
import java.util.Objects;
import java.util.Map;
import java.util.List;
import com.moviewebsite.api.catalogue.service.CatalogueService;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.admin.dto.AdminReviewDto;
import com.moviewebsite.api.admin.dto.ReviewVisibilityFilter;
import com.moviewebsite.api.admin.dto.UpdateReviewVisibilityRequest;
import com.moviewebsite.api.admin.error.AdminConflictException;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import com.moviewebsite.api.audit.service.AuditLogService;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.common.web.PageParams;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import com.moviewebsite.api.review.error.ReviewNotFoundException;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin review moderation: list, hide, restore (FR-022–FR-024). */
@Service
public class ReviewModerationService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final CatalogueService catalogueService;

    public ReviewModerationService(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            CatalogueService catalogueService) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.catalogueService = catalogueService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminReviewDto> search(
            ReviewVisibilityFilter visibility, Long tmdbMovieId, UUID catalogueMovieId, UUID authorId,
            int page, int size) {
        if (tmdbMovieId != null && tmdbMovieId <= 0) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "tmdbMovieId must be positive");
        }
        if (tmdbMovieId != null && catalogueMovieId != null) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "Filter by tmdbMovieId or catalogueMovieId, not both");
        }
        Page<ReviewEntity> result = reviewRepository.adminSearch(
                visibility == null ? null : visibility.toVisibility(), tmdbMovieId, catalogueMovieId, authorId,
                PageParams.of(page, size));
        return new PagedResponse<>(
                toDtos(result.getContent()),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    /** SPEC-006 §2.7: lock, compare, change, audit — one transaction; content and updatedAt untouched. */
    @Transactional
    public AdminReviewDto changeVisibility(UUID actorId, UUID reviewId, UpdateReviewVisibilityRequest request) {
        ReviewEntity review =
                reviewRepository.findByIdForUpdate(reviewId).orElseThrow(() -> new ReviewNotFoundException(reviewId));
        ReviewVisibility before = review.getVisibility();
        if (before == request.visibility()) {
            throw new AdminConflictException("VISIBILITY_UNCHANGED", "The review already has this visibility");
        }
        if (request.visibility() == ReviewVisibility.HIDDEN) {
            review.hide(userRepository.getReferenceById(actorId), Instant.now());
        } else {
            review.restore();
        }
        auditLogService.record(
                actorId,
                request.visibility() == ReviewVisibility.HIDDEN ? AuditAction.REVIEW_HIDDEN : AuditAction.REVIEW_RESTORED,
                AuditTargetType.REVIEW,
                reviewId,
                request.reason(),
                before.name(),
                request.visibility().name());
        return toDtos(List.of(review)).get(0);
    }

    /** One batched lookup of the catalogue entries behind the reviews (any status). */
    private List<AdminReviewDto> toDtos(List<ReviewEntity> reviews) {
        Map<UUID, CatalogueMovieEntity> entries = catalogueService.entries(reviews.stream()
                .map(ReviewEntity::getCatalogueMovieId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        return reviews.stream()
                .map(r -> AdminReviewDto.from(r, r.getCatalogueMovieId() == null ? null : entries.get(r.getCatalogueMovieId())))
                .toList();
    }
}
