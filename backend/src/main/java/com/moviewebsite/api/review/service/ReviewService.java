package com.moviewebsite.api.review.service;

import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.catalogue.service.CatalogueService;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.movie.service.MovieService;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.dto.CreateReviewRequest;
import com.moviewebsite.api.review.dto.MovieReviewsResponseDto;
import com.moviewebsite.api.review.dto.ReviewDto;
import com.moviewebsite.api.review.dto.UpdateReviewRequest;
import com.moviewebsite.api.review.error.ReviewAlreadyExistsException;
import com.moviewebsite.api.review.error.ReviewHiddenException;
import com.moviewebsite.api.review.error.ReviewNotFoundException;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.review.repository.ReviewRepository.RatingAggregate;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implements public review reads and authenticated owner-enforced review CRUD. */
@Service
public class ReviewService {

    private static final int MAX_PAGE = 500;
    private static final int MAX_PAGE_SIZE = 50;

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final MovieService movieService;
    private final CatalogueService catalogueService;

    public ReviewService(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            MovieService movieService,
            CatalogueService catalogueService) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.movieService = movieService;
        this.catalogueService = catalogueService;
    }

    @Transactional(readOnly = true)
    public MovieReviewsResponseDto listMovieReviews(
            long tmdbMovieId, UUID currentUserId, int page, int size) {
        validatePositiveMovieId(tmdbMovieId);
        return listReviews(
                reviewRepository.summarizeByMovieId(tmdbMovieId),
                pageable -> reviewRepository.findPublicPage(tmdbMovieId, currentUserId, pageable),
                currentUserId, page, size);
    }

    /** FR-041: reviews of a published catalogue entry; any other entry is 404 (FR-042). */
    @Transactional(readOnly = true)
    public MovieReviewsResponseDto listCatalogueReviews(
            UUID catalogueMovieId, UUID currentUserId, int page, int size) {
        catalogueService.requirePublished(catalogueMovieId);
        return listReviews(
                reviewRepository.summarizeByCatalogueMovieId(catalogueMovieId),
                pageable -> reviewRepository.findPublicPageByCatalogueMovieId(catalogueMovieId, currentUserId, pageable),
                currentUserId, page, size);
    }

    private MovieReviewsResponseDto listReviews(
            RatingAggregate summary,
            Function<PageRequest, Page<ReviewEntity>> pageQuery,
            UUID currentUserId,
            int page,
            int size) {
        if (page < 1 || page > MAX_PAGE) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "page must be between 1 and " + MAX_PAGE);
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "size must be between 1 and " + MAX_PAGE_SIZE);
        }

        long count = summary != null ? summary.getReviewCount() : 0L;
        Double average =
                (count > 0 && summary != null && summary.getAverageRating() != null)
                        ? Math.round(summary.getAverageRating() * 10.0) / 10.0
                        : null;

        Page<ReviewEntity> pageResult = pageQuery.apply(PageRequest.of(page - 1, size));

        List<ReviewDto> items =
                pageResult.getContent().stream()
                        .map(entity -> ReviewDto.from(entity, currentUserId))
                        .toList();

        PagedResponse<ReviewDto> paged =
                new PagedResponse<>(
                        items,
                        page,
                        size,
                        pageResult.getTotalElements(),
                        pageResult.getTotalPages());
        return new MovieReviewsResponseDto(average, count, paged);
    }

    @Transactional
    public ReviewDto createReview(UUID userId, long tmdbMovieId, CreateReviewRequest request) {
        validatePositiveMovieId(tmdbMovieId);
        if (reviewRepository.existsByUserIdAndTmdbMovieId(userId, tmdbMovieId)) {
            throw new ReviewAlreadyExistsException(tmdbMovieId);
        }

        UserEntity author =
                userRepository
                        .findById(userId)
                        .orElseThrow(() -> new InvalidCredentialsException("Authentication required"));

        // Verify the movie exists upstream (throws MovieNotFoundException -> 404 if absent).
        movieService.getMovieDetail(tmdbMovieId);

        Instant now = Instant.now();
        ReviewEntity entity =
                new ReviewEntity(
                        UUID.randomUUID(),
                        author,
                        tmdbMovieId,
                        request.rating().shortValue(),
                        request.content(),
                        now,
                        now);

        try {
            ReviewEntity saved = reviewRepository.saveAndFlush(entity);
            return ReviewDto.from(saved, userId);
        } catch (DataIntegrityViolationException ex) {
            throw new ReviewAlreadyExistsException(tmdbMovieId);
        }
    }

    /** FR-041: one review per user per published catalogue entry. */
    @Transactional
    public ReviewDto createCatalogueReview(UUID userId, UUID catalogueMovieId, CreateReviewRequest request) {
        catalogueService.requirePublished(catalogueMovieId);
        if (reviewRepository.existsByUserIdAndCatalogueMovieId(userId, catalogueMovieId)) {
            throw new ReviewAlreadyExistsException();
        }
        UserEntity author = userRepository
                .findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("Authentication required"));
        ReviewEntity entity = ReviewEntity.forCatalogueMovie(
                UUID.randomUUID(), author, catalogueMovieId, request.rating().shortValue(), request.content(),
                Instant.now());
        try {
            return ReviewDto.from(reviewRepository.saveAndFlush(entity), userId);
        } catch (DataIntegrityViolationException ex) {
            throw new ReviewAlreadyExistsException();
        }
    }

    @Transactional
    public ReviewDto updateReview(UUID userId, UUID reviewId, UpdateReviewRequest request) {
        ReviewEntity review =
                reviewRepository
                        .findByIdWithUser(reviewId)
                        .orElseThrow(() -> new ReviewNotFoundException(reviewId));

        if (!review.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to edit this review");
        }
        requireMovieVisible(review);
        if (review.isHidden()) {
            // OQ-FRD-017: content cannot change while hidden; deleting stays allowed.
            throw new ReviewHiddenException();
        }

        if (request.getRating() == null && !request.isContentProvided()) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "At least one of rating or content must be provided");
        }

        if (request.getRating() != null) {
            review.setRating(request.getRating().shortValue());
        }
        if (request.isContentProvided()) {
            review.setContent(request.getContent());
        }

        Instant now = Instant.now();
        if (now.isBefore(review.getCreatedAt())) {
            now = review.getCreatedAt();
        }
        review.setUpdatedAt(now);

        ReviewEntity saved = reviewRepository.saveAndFlush(review);
        return ReviewDto.from(saved, userId);
    }

    @Transactional
    public void deleteReview(UUID userId, UUID reviewId) {
        ReviewEntity review =
                reviewRepository
                        .findByIdWithUser(reviewId)
                        .orElseThrow(() -> new ReviewNotFoundException(reviewId));

        if (!review.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to delete this review");
        }
        requireMovieVisible(review);

        reviewRepository.delete(review);
    }

    /**
     * FR-042 / OQ-FRD-023: a review of a catalogue entry that is not {@code PUBLISHED} cannot be
     * edited or deleted by its author; it answers 404 (checked after ownership, before REVIEW_HIDDEN).
     */
    private void requireMovieVisible(ReviewEntity review) {
        if (review.getCatalogueMovieId() != null && !catalogueService.isPublished(review.getCatalogueMovieId())) {
            throw new ReviewNotFoundException(review.getId());
        }
    }

    private void validatePositiveMovieId(long tmdbMovieId) {
        if (tmdbMovieId < 1) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "tmdbMovieId must be positive");
        }
    }
}
