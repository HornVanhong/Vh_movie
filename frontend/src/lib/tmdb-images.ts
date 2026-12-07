export type TmdbPosterSize = "w342" | "w500" | "w780";
export type TmdbBackdropSize = "w780" | "w1280" | "original";

const TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p";

/** Builds a safe TMDB CDN image URL or returns null when no path exists. */
export function getTmdbImageUrl(
  path: string | null | undefined,
  size: TmdbPosterSize | TmdbBackdropSize = "w500"
): string | null {
  if (!path || !path.trim()) return null;
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  return `${TMDB_IMAGE_BASE}/${size}${normalizedPath}`;
}

/** Extracts a 4-digit release year from an ISO date string when valid. */
export function getReleaseYear(releaseDate: string | null | undefined): string | null {
  if (!releaseDate) return null;
  const match = releaseDate.trim().match(/^(\d{4})/);
  return match ? match[1] : null;
}

/** Formats a numeric rating to one decimal place when available. */
export function formatRating(voteAverage: number | null | undefined): string | null {
  if (voteAverage === null || voteAverage === undefined || Number.isNaN(voteAverage)) {
    return null;
  }
  return voteAverage > 0 ? voteAverage.toFixed(1) : null;
}
