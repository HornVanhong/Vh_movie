package com.moviewebsite.api.watchlist.service;

import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.movie.service.MovieService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import com.moviewebsite.api.watchlist.dto.WatchlistItemDto;
import com.moviewebsite.api.watchlist.dto.WatchlistStatusDto;
import com.moviewebsite.api.watchlist.error.WatchlistAlreadyExistsException;
import com.moviewebsite.api.watchlist.error.WatchlistItemNotFoundException;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enforces principal ownership and manages persisted personal watchlists. */
@Service
public class WatchlistService {

    private static final int MAX_PAGE = 500;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_TITLE_LENGTH = 300;
    private static final int MAX_POSTER_PATH_LENGTH = 255;

    private final WatchlistRepository watchlistRepository;
    private final UserRepository userRepository;
    private final MovieService movieService;

    public WatchlistService(
            WatchlistRepository watchlistRepository,
            UserRepository userRepository,
            MovieService movieService) {
        this.watchlistRepository = watchlistRepository;
        this.userRepository = userRepository;
        this.movieService = movieService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<WatchlistItemDto> listWatchlist(UUID userId, int page, int size) {
        if (page < 1 || page > MAX_PAGE) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "page must be between 1 and " + MAX_PAGE);
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "size must be between 1 and " + MAX_PAGE_SIZE);
        }

        Page<WatchlistItemEntity> pageResult =
                watchlistRepository.findByUserIdOrderByCreatedAtDesc(
                        userId, PageRequest.of(page - 1, size));

        List<WatchlistItemDto> items =
                pageResult.getContent().stream().map(WatchlistItemDto::from).toList();
        return new PagedResponse<>(
                items,
                page,
                size,
                pageResult.getTotalElements(),
                pageResult.getTotalPages());
    }

    @Transactional
    public WatchlistItemDto addToWatchlist(UUID userId, long tmdbMovieId) {
        validatePositiveMovieId(tmdbMovieId);
        if (watchlistRepository.existsByUserIdAndTmdbMovieId(userId, tmdbMovieId)) {
            throw new WatchlistAlreadyExistsException(tmdbMovieId);
        }

        UserEntity user =
                userRepository
                        .findById(userId)
                        .orElseThrow(() -> new InvalidCredentialsException("Authentication required"));

        MovieDetailDto detail = movieService.getMovieDetail(tmdbMovieId);
        WatchlistItemEntity entity =
                new WatchlistItemEntity(
                        UUID.randomUUID(),
                        user,
                        detail.tmdbMovieId(),
                        truncate(detail.title(), MAX_TITLE_LENGTH),
                        truncate(detail.posterPath(), MAX_POSTER_PATH_LENGTH),
                        extractReleaseYear(detail.releaseDate()),
                        Instant.now());

        try {
            WatchlistItemEntity saved = watchlistRepository.saveAndFlush(entity);
            return WatchlistItemDto.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new WatchlistAlreadyExistsException(tmdbMovieId);
        }
    }

    @Transactional(readOnly = true)
    public WatchlistStatusDto getStatus(UUID userId, long tmdbMovieId) {
        validatePositiveMovieId(tmdbMovieId);
        return new WatchlistStatusDto(
                tmdbMovieId, watchlistRepository.existsByUserIdAndTmdbMovieId(userId, tmdbMovieId));
    }

    @Transactional
    public void removeFromWatchlist(UUID userId, long tmdbMovieId) {
        validatePositiveMovieId(tmdbMovieId);
        long deleted = watchlistRepository.deleteByUserIdAndTmdbMovieId(userId, tmdbMovieId);
        if (deleted == 0) {
            throw new WatchlistItemNotFoundException(tmdbMovieId);
        }
    }

    private void validatePositiveMovieId(long tmdbMovieId) {
        if (tmdbMovieId < 1) {
            throw new InvalidMovieRequestException(
                    "VALIDATION_ERROR", "tmdbMovieId must be positive");
        }
    }

    private Short extractReleaseYear(String releaseDate) {
        if (releaseDate == null || releaseDate.length() < 4) {
            return null;
        }
        String prefix = releaseDate.substring(0, 4);
        if (!prefix.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(prefix);
            if (parsed < 1800 || parsed > Short.MAX_VALUE) {
                return null;
            }
            return (short) parsed;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
