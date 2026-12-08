package com.moviewebsite.api.admin.controller;

import com.moviewebsite.api.admin.dto.AdminReviewDto;
import com.moviewebsite.api.admin.dto.ReviewVisibilityFilter;
import com.moviewebsite.api.admin.dto.UpdateReviewVisibilityRequest;
import com.moviewebsite.api.admin.service.ReviewModerationService;
import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.common.dto.PagedResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin review moderation (FR-022–FR-024). */
@RestController
@RequestMapping("/api/v1/admin/reviews")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReviewController {

    private final ReviewModerationService moderationService;

    public AdminReviewController(ReviewModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AdminReviewDto>> search(
            @RequestParam(defaultValue = "ALL") ReviewVisibilityFilter visibility,
            @RequestParam(required = false) Long tmdbMovieId,
            @RequestParam(required = false) UUID catalogueMovieId,
            @RequestParam(required = false) UUID authorId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(moderationService.search(visibility, tmdbMovieId, catalogueMovieId, authorId, page, size));
    }

    @PatchMapping("/{reviewId}/visibility")
    public ResponseEntity<AdminReviewDto> changeVisibility(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID reviewId,
            @Valid @RequestBody UpdateReviewVisibilityRequest request) {
        return ResponseEntity.ok(moderationService.changeVisibility(principal.userId(), reviewId, request));
    }
}
