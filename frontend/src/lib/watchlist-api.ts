import { apiFetch } from "@/lib/api-client";
import { ensureCsrfToken } from "@/lib/auth-api";
import type { PagedResponse } from "@/types/api";
import type { WatchlistItemDto, WatchlistStatusDto } from "@/types/watchlist";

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
  tmdbMovieId: number,
  signal?: AbortSignal
): Promise<WatchlistStatusDto> {
  return apiFetch<WatchlistStatusDto>(
    `/users/me/watchlist/${tmdbMovieId}/status`,
    { method: "GET", signal }
  );
}

export async function addToWatchlist(
  tmdbMovieId: number
): Promise<WatchlistItemDto> {
  await ensureCsrfToken();
  return apiFetch<WatchlistItemDto>("/users/me/watchlist", {
    method: "POST",
    body: JSON.stringify({ tmdbMovieId }),
  });
}

export async function removeFromWatchlist(tmdbMovieId: number): Promise<void> {
  await ensureCsrfToken();
  return apiFetch<void>(`/users/me/watchlist/${tmdbMovieId}`, {
    method: "DELETE",
  });
}
