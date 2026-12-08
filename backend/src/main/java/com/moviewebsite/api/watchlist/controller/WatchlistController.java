package com.moviewebsite.api.watchlist.controller;

import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.catalogue.service.CatalogueIds;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.watchlist.dto.AddWatchlistRequest;
import com.moviewebsite.api.watchlist.dto.WatchlistItemDto;
import com.moviewebsite.api.watchlist.dto.WatchlistStatusDto;
import com.moviewebsite.api.watchlist.service.WatchlistService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated personal watchlist endpoints scoped exclusively to the signed-in user. */
@RestController
@RequestMapping("/api/v1/users/me/watchlist")
public class WatchlistController {

    private final WatchlistService watchlistService;

    public WatchlistController(WatchlistService watchlistService) {
        this.watchlistService = watchlistService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<WatchlistItemDto>> listWatchlist(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(watchlistService.listWatchlist(requireUserId(principal), page, size));
    }

    @PostMapping
    public ResponseEntity<WatchlistItemDto> addToWatchlist(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AddWatchlistRequest request) {
        UUID userId = requireUserId(principal);
        WatchlistItemDto created = request.catalogueMovieId() != null
                ? watchlistService.addCatalogueMovie(userId, request.catalogueMovieId())
                : watchlistService.addToWatchlist(userId, request.tmdbMovieId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{tmdbMovieId}/status")
    public ResponseEntity<WatchlistStatusDto> getWatchlistStatus(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable long tmdbMovieId) {
        return ResponseEntity.ok(watchlistService.getStatus(requireUserId(principal), tmdbMovieId));
    }

    @DeleteMapping("/{tmdbMovieId}")
    public ResponseEntity<Void> removeFromWatchlist(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable long tmdbMovieId) {
        watchlistService.removeFromWatchlist(requireUserId(principal), tmdbMovieId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/catalogue/{catalogueMovieId}/status")
    public ResponseEntity<WatchlistStatusDto> getCatalogueWatchlistStatus(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String catalogueMovieId) {
        return ResponseEntity.ok(watchlistService.getCatalogueStatus(
                requireUserId(principal), CatalogueIds.parseMovieId(catalogueMovieId)));
    }

    @DeleteMapping("/catalogue/{catalogueMovieId}")
    public ResponseEntity<Void> removeCatalogueMovie(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String catalogueMovieId) {
        watchlistService.removeCatalogueMovie(requireUserId(principal), CatalogueIds.parseMovieId(catalogueMovieId));
        return ResponseEntity.noContent().build();
    }

    private UUID requireUserId(AuthenticatedUser principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required");
        }
        return principal.userId();
    }
}
