import { apiFetch } from "@/lib/api-client";
import type { CatalogueMovieDto, CatalogueMovieListResponse, MovieRef } from "@/types/catalogue";

/** Public reads of published VH Movie catalogue entries (FR-037–FR-039). */

export interface CatalogueListParams {
  query?: string;
  year?: number | null;
  limit?: number;
}

export function fetchCatalogueMovies(
  params: CatalogueListParams = {},
  signal?: AbortSignal
): Promise<CatalogueMovieListResponse> {
  const search = new URLSearchParams();
  if (params.query) search.set("query", params.query);
  if (params.query && params.year) search.set("year", String(params.year));
  if (params.limit) search.set("limit", String(params.limit));
  const qs = search.toString();
  return apiFetch<CatalogueMovieListResponse>(`/catalogue/movies${qs ? `?${qs}` : ""}`, { signal });
}

export function fetchCatalogueMovie(id: string, signal?: AbortSignal): Promise<CatalogueMovieDto> {
  return apiFetch<CatalogueMovieDto>(`/catalogue/movies/${encodeURIComponent(id)}`, { signal });
}

/** Path of a catalogue entry's public detail page. */
export function catalogueMoviePath(id: string): string {
  return `/movies/custom/${encodeURIComponent(id)}`;
}

/** Public page of the movie a ref points at. */
export function moviePagePath(ref: MovieRef): string {
  return ref.source === "TMDB" ? `/movies/${ref.id}` : catalogueMoviePath(ref.id);
}

/** Year from an ISO `YYYY-MM-DD` date, without timezone shifts. */
export function yearOf(date: string | null | undefined): number | null {
  const match = date ? /^(\d{4})-/.exec(date) : null;
  return match ? Number(match[1]) : null;
}
