import { apiFetch } from "@/lib/api-client";
import { ensureCsrfToken } from "@/lib/auth-api";
import type { PagedResponse } from "@/types/api";
import type { MovieRef } from "@/types/catalogue";
import type { WatchlistItemDto, WatchlistStatusDto } from "@/types/watchlist";

/** Per-movie path segment: `/{tmdbId}` or `/catalogue/{uuid}` (SPEC-007 §3). */
function itemPath(ref: MovieRef): string {
  return ref.source === "TMDB"
    ? `/users/me/watchlist/${ref.id}`
    : `/users/me/watchlist/catalogue/${encodeURIComponent(ref.id)}`;
}

export function fetchWatchlist(
  page = 1,
  size = 20,
  signal?: AbortSignal
): Promise<PagedResponse<WatchlistItemDto>> {
  return apiFetch<PagedResponse<WatchlistItemDto>>(
    `/users/me/watchlist?page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export function fetchWatchlistStatus(
  ref: MovieRef,
  signal?: AbortSignal
): Promise<WatchlistStatusDto> {
  return apiFetch<WatchlistStatusDto>(`${itemPath(ref)}/status`, { method: "GET", signal });
}

export async function addToWatchlist(ref: MovieRef): Promise<WatchlistItemDto> {
  await ensureCsrfToken();
  return apiFetch<WatchlistItemDto>("/users/me/watchlist", {
    method: "POST",
    body: JSON.stringify(
      ref.source === "TMDB" ? { tmdbMovieId: ref.id } : { catalogueMovieId: ref.id }
    ),
  });
}

export async function removeFromWatchlist(ref: MovieRef): Promise<void> {
  await ensureCsrfToken();
  return apiFetch<void>(itemPath(ref), { method: "DELETE" });
}
