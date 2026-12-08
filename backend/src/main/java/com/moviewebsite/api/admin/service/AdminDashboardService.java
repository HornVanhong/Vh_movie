package com.moviewebsite.api.admin.service;

import com.moviewebsite.api.admin.dto.AdminSummaryDto;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Summary counts for the admin overview (FR-018); never calls TMDB. */
@Service
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final WatchlistRepository watchlistRepository;

    public AdminDashboardService(
            UserRepository userRepository,
            ReviewRepository reviewRepository,
            WatchlistRepository watchlistRepository) {
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.watchlistRepository = watchlistRepository;
    }

    /** REPEATABLE_READ gives every count the same PostgreSQL snapshot (SPEC-006 §2.9). */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminSummaryDto summary() {
        return new AdminSummaryDto(
                userRepository.count(),
                userRepository.countByStatus(UserStatus.ACTIVE),
                userRepository.countByStatus(UserStatus.SUSPENDED),
                userRepository.countByRole(UserRole.ADMIN),
                reviewRepository.count(),
                reviewRepository.countByVisibility(ReviewVisibility.VISIBLE),
                reviewRepository.countByVisibility(ReviewVisibility.HIDDEN),
                watchlistRepository.count(),
                watchlistRepository.countDistinctUsers(),
                Instant.now());
    }
}
