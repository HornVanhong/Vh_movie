package com.moviewebsite.api.review.controller;

import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.catalogue.service.CatalogueIds;
import com.moviewebsite.api.review.dto.CreateReviewRequest;
import com.moviewebsite.api.review.dto.MovieReviewsResponseDto;
import com.moviewebsite.api.review.dto.ReviewDto;
import com.moviewebsite.api.review.dto.UpdateReviewRequest;
import com.moviewebsite.api.review.service.ReviewService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public review listing and authenticated owner-enforced review CRUD endpoints. */
@RestController
@RequestMapping("/api/v1")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/movies/{tmdbMovieId}/reviews")
    public ResponseEntity<MovieReviewsResponseDto> listMovieReviews(
            @PathVariable long tmdbMovieId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        UUID currentUserId = principal != null ? principal.userId() : null;
        return ResponseEntity.ok(
                reviewService.listMovieReviews(tmdbMovieId, currentUserId, page, size));
    }

    @PostMapping("/movies/{tmdbMovieId}/reviews")
    public ResponseEntity<ReviewDto> createReview(
            @PathVariable long tmdbMovieId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateReviewRequest request) {
        ReviewDto created =
                reviewService.createReview(requireUserId(principal), tmdbMovieId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/catalogue/movies/{catalogueMovieId}/reviews")
    public ResponseEntity<MovieReviewsResponseDto> listCatalogueReviews(
            @PathVariable String catalogueMovieId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        UUID currentUserId = principal != null ? principal.userId() : null;
        return ResponseEntity.ok(reviewService.listCatalogueReviews(
                CatalogueIds.parseMovieId(catalogueMovieId), currentUserId, page, size));
    }

    @PostMapping("/catalogue/movies/{catalogueMovieId}/reviews")
    public ResponseEntity<ReviewDto> createCatalogueReview(
            @PathVariable String catalogueMovieId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateReviewRequest request) {
        ReviewDto created = reviewService.createCatalogueReview(
                requireUserId(principal), CatalogueIds.parseMovieId(catalogueMovieId), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/reviews/{reviewId}")
    public ResponseEntity<ReviewDto> updateReview(
            @PathVariable UUID reviewId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UpdateReviewRequest request) {
        return ResponseEntity.ok(
                reviewService.updateReview(requireUserId(principal), reviewId, request));
    }

    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(
            @PathVariable UUID reviewId,
            @AuthenticationPrincipal AuthenticatedUser principal) {
        reviewService.deleteReview(requireUserId(principal), reviewId);
        return ResponseEntity.noContent().build();
    }

    private UUID requireUserId(AuthenticatedUser principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required");
        }
        return principal.userId();
    }
}
