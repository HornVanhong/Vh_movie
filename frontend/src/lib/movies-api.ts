import { apiFetch } from "@/lib/api-client";
import type { PagedResponse } from "@/types/api";
import type {
  CollectionType,
  DiscoverSortBy,
  GenreDto,
  MovieDetailDto,
  MovieSummaryDto,
} from "@/types/movie";

/** Fetches a paginated movie collection via the same-origin `/api/v1` proxy. */
export function fetchMovieCollection(
  collection: CollectionType,
  page = 1,
  signal?: AbortSignal
): Promise<PagedResponse<MovieSummaryDto>> {
  return apiFetch<PagedResponse<MovieSummaryDto>>(
    `/movies/collections/${collection}?page=${page}`,
    { signal }
  );
}

/** Searches movies by title and optional release year via `/api/v1/movies/search`. */
export function searchMovies(
  params: { query: string; year?: number | null; page?: number },
  signal?: AbortSignal
): Promise<PagedResponse<MovieSummaryDto>> {
  const sp = new URLSearchParams();
  sp.set("query", params.query.trim());
  if (params.year) sp.set("year", String(params.year));
  sp.set("page", String(params.page ?? 1));
  return apiFetch<PagedResponse<MovieSummaryDto>>(`/movies/search?${sp.toString()}`, {
    signal,
  });
}

/** Fetches the official TMDB movie genres list. */
export function fetchMovieGenres(signal?: AbortSignal): Promise<GenreDto[]> {
  return apiFetch<GenreDto[]>("/movies/genres", { signal });
}

/** Discovers movies filtered by genre, optional year, and allowlisted sort order. */
export function discoverMovies(
  params: {
    genreId?: number | null;
    year?: number | null;
    sortBy?: DiscoverSortBy;
    page?: number;
  },
  signal?: AbortSignal
): Promise<PagedResponse<MovieSummaryDto>> {
  const sp = new URLSearchParams();
  if (params.genreId) sp.set("genreId", String(params.genreId));
  if (params.year) sp.set("year", String(params.year));
  sp.set("sortBy", params.sortBy ?? "popularity.desc");
  sp.set("page", String(params.page ?? 1));
  return apiFetch<PagedResponse<MovieSummaryDto>>(`/movies/discover?${sp.toString()}`, {
    signal,
  });
}

/** Fetches full metadata, top cast, and trailer videos for a movie ID. */
export function fetchMovieDetail(
  tmdbMovieId: number,
  signal?: AbortSignal
): Promise<MovieDetailDto> {
  return apiFetch<MovieDetailDto>(`/movies/${tmdbMovieId}`, { signal });
}
