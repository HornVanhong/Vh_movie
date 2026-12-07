export type TmdbPosterSize = "w185" | "w342" | "w500" | "w780";
export type TmdbBackdropSize = "w780" | "w1280" | "original";

const TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p";
const SAFE_YOUTUBE_KEY_RE = /^[A-Za-z0-9_-]{6,20}$/;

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

/** Formats an ISO release date cleanly (e.g., "Oct 15, 1999"). */
export function formatReleaseDate(releaseDate: string | null | undefined): string | null {
  if (!releaseDate || !releaseDate.trim()) return null;
  const parsed = new Date(`${releaseDate.trim()}T00:00:00Z`);
  if (Number.isNaN(parsed.getTime())) return releaseDate.trim();
  return parsed.toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    year: "numeric",
    timeZone: "UTC",
  });
}

/** Formats runtime minutes as "2h 19m" or "45m". */
export function formatRuntime(minutes: number | null | undefined): string | null {
  if (minutes === null || minutes === undefined || minutes <= 0) return null;
  const hours = Math.floor(minutes / 60);
  const mins = minutes % 60;
  if (hours === 0) return `${mins}m`;
  if (mins === 0) return `${hours}h`;
  return `${hours}h ${mins}m`;
}

/** Validates YouTube video keys before constructing an embed URL. */
export function isSafeYoutubeKey(key: string | null | undefined): boolean {
  return Boolean(key && SAFE_YOUTUBE_KEY_RE.test(key.trim()));
}

/** Formats a numeric rating to one decimal place when available. */
export function formatRating(voteAverage: number | null | undefined): string | null {
  if (voteAverage === null || voteAverage === undefined || Number.isNaN(voteAverage)) {
    return null;
  }
  return voteAverage > 0 ? voteAverage.toFixed(1) : null;
}
