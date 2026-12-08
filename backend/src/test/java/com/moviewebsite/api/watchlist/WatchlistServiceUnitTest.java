package com.moviewebsite.api.watchlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.movie.service.MovieService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import com.moviewebsite.api.watchlist.dto.WatchlistItemDto;
import com.moviewebsite.api.watchlist.error.WatchlistAlreadyExistsException;
import com.moviewebsite.api.watchlist.error.WatchlistItemNotFoundException;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import com.moviewebsite.api.watchlist.service.WatchlistService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Unit tests for WatchlistService snapshot extraction, validation, and conflict handling. */
class WatchlistServiceUnitTest {

    private WatchlistRepository watchlistRepository;
    private UserRepository userRepository;
    private MovieService movieService;
    private WatchlistService watchlistService;
    private UUID userId;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        watchlistRepository = mock(WatchlistRepository.class);
        userRepository = mock(UserRepository.class);
        movieService = mock(MovieService.class);
        watchlistService = new WatchlistService(watchlistRepository, userRepository, movieService,
                mock(com.moviewebsite.api.catalogue.service.CatalogueService.class));
        userId = UUID.randomUUID();
        user = new UserEntity(
                userId,
                "user@example.com",
                "User",
                "$2a$12$hash",
                UserRole.USER,
                UserStatus.ACTIVE,
                Instant.now(),
                Instant.now());
    }

    @Test
    void addToWatchlistExtractsMinimalSnapshotAndHandlesMissingOptionalFields() {
        when(watchlistRepository.existsByUserIdAndTmdbMovieId(userId, 550L)).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(movieService.getMovieDetail(550L))
                .thenReturn(new MovieDetailDto(
                        550L,
                        "  Fight Club  ",
                        null,
                        "Overview",
                        "/poster.jpg",
                        null,
                        "1999-10-15",
                        139,
                        8.4,
                        1000,
                        List.of(),
                        List.of(),
                        List.of()));
        when(watchlistRepository.saveAndFlush(any(WatchlistItemEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        WatchlistItemDto dto = watchlistService.addToWatchlist(userId, 550L);

        assertThat(dto.tmdbMovieId()).isEqualTo(550L);
        assertThat(dto.movieTitle()).isEqualTo("Fight Club");
        assertThat(dto.posterPath()).isEqualTo("/poster.jpg");
        assertThat(dto.releaseYear()).isEqualTo(1999);
    }

    @Test
    void addToWatchlistMapsConcurrentUniqueConstraintViolationToConflict() {
        when(watchlistRepository.existsByUserIdAndTmdbMovieId(userId, 550L)).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(movieService.getMovieDetail(550L))
                .thenReturn(new MovieDetailDto(
                        550L,
                        "Fight Club",
                        null,
                        null,
                        null,
                        null,
                        "invalid-date",
                        null,
                        null,
                        null,
                        List.of(),
                        List.of(),
                        List.of()));
        when(watchlistRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uq_watchlist_user_movie"));

        assertThatThrownBy(() -> watchlistService.addToWatchlist(userId, 550L))
                .isInstanceOf(WatchlistAlreadyExistsException.class);
    }

    @Test
    void removeThrowsNotFoundWhenAbsentAndListValidatesPageBounds() {
        when(watchlistRepository.deleteByUserIdAndTmdbMovieId(userId, 999L)).thenReturn(0L);

        assertThatThrownBy(() -> watchlistService.removeFromWatchlist(userId, 999L))
                .isInstanceOf(WatchlistItemNotFoundException.class);

        assertThatThrownBy(() -> watchlistService.listWatchlist(userId, 0, 20))
                .isInstanceOf(InvalidMovieRequestException.class);
        assertThatThrownBy(() -> watchlistService.listWatchlist(userId, 1, 51))
                .isInstanceOf(InvalidMovieRequestException.class);
    }
}
