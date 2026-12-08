package com.moviewebsite.api.catalogue.controller;

import com.moviewebsite.api.catalogue.dto.CatalogueMovieDto;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieListResponse;
import com.moviewebsite.api.catalogue.service.CatalogueIds;
import com.moviewebsite.api.catalogue.service.CatalogueService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public catalogue reads (FR-037–FR-039); only {@code PUBLISHED} entries are visible. */
@RestController
@RequestMapping("/api/v1/catalogue/movies")
public class CatalogueController {

    private final CatalogueService catalogueService;

    public CatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping
    public ResponseEntity<CatalogueMovieListResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "" + CatalogueService.MAX_LIMIT) int limit) {
        return ResponseEntity.ok(catalogueService.list(query, year, limit));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CatalogueMovieDto> get(@PathVariable String id) {
        return ResponseEntity.ok(catalogueService.getPublished(CatalogueIds.parseMovieId(id)));
    }
}
