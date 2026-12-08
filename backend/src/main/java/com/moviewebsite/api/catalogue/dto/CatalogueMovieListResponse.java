package com.moviewebsite.api.catalogue.dto;

import java.util.List;

/** Public list wrapper (FR-038, FR-039); no pagination in this release (OQ-FRD-030). */
public record CatalogueMovieListResponse(List<CatalogueMovieSummaryDto> results) {}
