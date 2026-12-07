package com.moviewebsite.api.movie.controller;

import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.movie.dto.CollectionType;
import com.moviewebsite.api.movie.dto.DiscoverSortBy;
import com.moviewebsite.api.movie.dto.GenreDto;
import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.dto.MovieSummaryDto;
import com.moviewebsite.api.movie.service.MovieService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public REST endpoints for browsing, searching, filtering, and inspecting movies. */
@RestController
@RequestMapping("/api/v1/movies")
public class MovieController {

    private final MovieService movieService;

    public MovieController(MovieService movieService) {
        this.movieService = movieService;
    }

    @GetMapping("/collections/{collection}")
    public ResponseEntity<PagedResponse<MovieSummaryDto>> getCollection(
            @PathVariable String collection,
            @RequestParam(defaultValue = "1") int page) {
        CollectionType type = CollectionType.fromSlug(collection);
        return ResponseEntity.ok(movieService.getCollection(type, page));
    }

    @GetMapping("/search")
    public ResponseEntity<PagedResponse<MovieSummaryDto>> searchMovies(
            @RequestParam String query,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "1") int page) {
        return ResponseEntity.ok(movieService.searchMovies(query, year, page));
    }

    @GetMapping("/genres")
    public ResponseEntity<List<GenreDto>> getGenres() {
        return ResponseEntity.ok(movieService.getGenres());
    }

    @GetMapping("/discover")
    public ResponseEntity<PagedResponse<MovieSummaryDto>> discoverMovies(
            @RequestParam(required = false) Integer genreId,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "popularity.desc") String sortBy,
            @RequestParam(defaultValue = "1") int page) {
        DiscoverSortBy sort = DiscoverSortBy.fromValue(sortBy);
        return ResponseEntity.ok(movieService.discoverMovies(genreId, year, sort, page));
    }

    @GetMapping("/{tmdbMovieId}")
    public ResponseEntity<MovieDetailDto> getMovieDetail(@PathVariable long tmdbMovieId) {
        return ResponseEntity.ok(movieService.getMovieDetail(tmdbMovieId));
    }
}
