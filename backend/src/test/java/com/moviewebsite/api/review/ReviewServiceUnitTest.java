package com.moviewebsite.api.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.movie.service.MovieService;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.dto.CreateReviewRequest;
import com.moviewebsite.api.review.dto.MovieReviewsResponseDto;
import com.moviewebsite.api.review.dto.ReviewDto;
import com.moviewebsite.api.review.dto.UpdateReviewRequest;
import com.moviewebsite.api.review.error.ReviewAlreadyExistsException;
import com.moviewebsite.api.review.error.ReviewNotFoundException;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.review.repository.ReviewRepository.RatingAggregate;
import com.moviewebsite.api.review.service.ReviewService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

/** Unit tests for ReviewService aggregate rounding, normalization, validation, and ownership. */
class ReviewServiceUnitTest {

    private ReviewRepository reviewRepository;
    private UserRepository userRepository;
    private MovieService movieService;
    private ReviewService reviewService;
    private UUID ownerId;
    private UUID otherId;
    private UserEntity owner;

    @BeforeEach
    void setUp() {
        reviewRepository = mock(ReviewRepository.class);
        userRepository = mock(UserRepository.class);
        movieService = mock(MovieService.class);
        reviewService = new ReviewService(reviewRepository, userRepository, movieService,
                mock(com.moviewebsite.api.catalogue.service.CatalogueService.class));

        ownerId = UUID.randomUUID();
        otherId = UUID.randomUUID();
        owner =
                new UserEntity(
                        ownerId,
                        "owner@example.com",
                        "Owner",
                        "$2a$12$hash",
                        UserRole.USER,
                        UserStatus.ACTIVE,
                        Instant.now(),
                        Instant.now());
    }

    @Test
    void listMovieReviewsRoundsAverageToOneDecimalAndHandlesEmptyMovie() {
        when(reviewRepository.summarizeByMovieId(550L))
                .thenReturn(
                        new RatingAggregate() {
                            @Override
                            public long getReviewCount() {
                                return 3L;
                            }

                            @Override
                            public Double getAverageRating() {
                                return 4.333333;
                            }
                        });
        ReviewEntity r =
                new ReviewEntity(
                        UUID.randomUUID(),
                        owner,
                        550L,
                        (short) 5,
                        "Great!",
                        Instant.now(),
                        Instant.now());
        when(reviewRepository.findPublicPage(eq(550L), eq(ownerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(r)));

        MovieReviewsResponseDto res = reviewService.listMovieReviews(550L, ownerId, 1, 10);
        assertThat(res.averageRating()).isEqualTo(4.3);
        assertThat(res.reviewCount()).isEqualTo(3L);
        assertThat(res.reviews().items()).hasSize(1);
        assertThat(res.reviews().items().get(0).isOwner()).isTrue();
        assertThat(res.reviews().items().get(0).authorDisplayName()).isEqualTo("Owner");

        when(reviewRepository.summarizeByMovieId(999L))
                .thenReturn(
                        new RatingAggregate() {
                            @Override
                            public long getReviewCount() {
                                return 0L;
                            }

                            @Override
                            public Double getAverageRating() {
                                return null;
                            }
                        });
        when(reviewRepository.findPublicPage(eq(999L), org.mockito.ArgumentMatchers.isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        MovieReviewsResponseDto emptyRes = reviewService.listMovieReviews(999L, null, 1, 10);
        assertThat(emptyRes.averageRating()).isNull();
        assertThat(emptyRes.reviewCount()).isZero();
    }

    @Test
    void createReviewNormalizesBlankContentToNullAndMapsUniqueViolation() {
        when(reviewRepository.existsByUserIdAndTmdbMovieId(ownerId, 550L)).thenReturn(false);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(movieService.getMovieDetail(550L))
                .thenReturn(
                        new MovieDetailDto(
                                550L,
                                "Fight Club",
                                null,
                                null,
                                null,
                                null,
                                "1999-10-15",
                                139,
                                8.4,
                                1000,
                                List.of(),
                                List.of(),
                                List.of()));
        when(reviewRepository.saveAndFlush(any(ReviewEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReviewDto created =
                reviewService.createReview(ownerId, 550L, new CreateReviewRequest(4, "   "));
        assertThat(created.rating()).isEqualTo(4);
        assertThat(created.content()).isNull();
        assertThat(created.isOwner()).isTrue();

        when(reviewRepository.saveAndFlush(any(ReviewEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uq_reviews_user_movie"));
        assertThatThrownBy(
                        () -> reviewService.createReview(ownerId, 550L, new CreateReviewRequest(5, "Nice")))
                .isInstanceOf(ReviewAlreadyExistsException.class);
    }

    @Test
    void updateAndDeleteEnforceOwnershipAndValidateEmptyPatch() {
        UUID reviewId = UUID.randomUUID();
        ReviewEntity existing =
                new ReviewEntity(
                        reviewId,
                        owner,
                        550L,
                        (short) 5,
                        "Initial",
                        Instant.now().minusSeconds(60),
                        Instant.now().minusSeconds(60));
        when(reviewRepository.findByIdWithUser(reviewId)).thenReturn(Optional.of(existing));
        when(reviewRepository.findByIdWithUser(any()))
                .thenAnswer(inv -> inv.getArgument(0).equals(reviewId) ? Optional.of(existing) : Optional.empty());

        assertThatThrownBy(
                        () ->
                                reviewService.updateReview(
                                        otherId, reviewId, new UpdateReviewRequest(2, "Hacked", true)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reviewService.deleteReview(otherId, reviewId))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(
                        () -> reviewService.updateReview(ownerId, reviewId, new UpdateReviewRequest()))
                .isInstanceOf(InvalidMovieRequestException.class);

        assertThatThrownBy(() -> reviewService.deleteReview(ownerId, UUID.randomUUID()))
                .isInstanceOf(ReviewNotFoundException.class);
    }
}
