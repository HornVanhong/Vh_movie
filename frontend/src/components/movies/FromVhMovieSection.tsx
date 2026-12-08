"use client";

import { useEffect, useId, useState } from "react";
import { AlertCircle, RefreshCw } from "lucide-react";
import { MovieCardSkeleton, MovieCardView } from "@/components/movies/MovieCard";
import { Button } from "@/components/ui/button";
import { catalogueMoviePath, fetchCatalogueMovies, yearOf } from "@/lib/catalogue-api";
import type { CatalogueMovieSummaryDto } from "@/types/catalogue";

interface FromVhMovieSectionProps {
  /** `carousel` on the home page, `block` above search results. */
  variant: "carousel" | "block";
  /** Search text; when set, only matching entries are listed. */
  query?: string;
  year?: number | null;
  limit?: number;
}

const TITLE = "From VH Movie";

/**
 * Published VH Movie catalogue entries (FR-038, FR-039). It has its own fetch, loading, error and
 * Retry, so a TMDB failure elsewhere on the page does not affect it, and vice versa. It renders
 * nothing when there are no entries.
 */
export function FromVhMovieSection({ variant, query, year, limit }: FromVhMovieSectionProps) {
  const headingId = useId();
  const [movies, setMovies] = useState<CatalogueMovieSummaryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    fetchCatalogueMovies({ query, year, limit }, controller.signal)
      .then((res) => {
        if (controller.signal.aborted) return;
        // A malformed response hides this section instead of breaking the page around it.
        setMovies(Array.isArray(res?.results) ? res.results : []);
        setLoading(false);
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted || (err as Error)?.name === "AbortError") return;
        setMovies([]);
        setError(err instanceof Error && err.message ? err.message : "VH Movie entries are unavailable right now.");
        setLoading(false);
      });
    return () => controller.abort();
  }, [query, year, limit, nonce]);

  if (!loading && !error && movies.length === 0) return null;

  const itemClass =
    variant === "carousel" ? "w-[150px] shrink-0 snap-start sm:w-[175px] md:w-[190px]" : "";
  const listClass =
    variant === "carousel"
      ? "flex gap-4 overflow-x-auto rounded-xl pb-3 pt-1 snap-x focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
      : "grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5";

  return (
    <section
      aria-labelledby={headingId}
      className={
        variant === "block"
          ? "space-y-4 rounded-2xl border border-red-500/20 bg-red-950/10 p-4 sm:p-5"
          : "space-y-4"
      }
    >
      <div>
        <h2 id={headingId} className="text-xl font-bold tracking-tight text-white sm:text-2xl">
          {TITLE}
        </h2>
        <p className="mt-0.5 text-xs text-zinc-400 sm:text-sm">
          {query ? "Matching titles added by VH Movie" : "Titles added by the VH Movie team"}
        </p>
      </div>

      {loading && (
        <div aria-busy="true" aria-label={`Loading ${TITLE}`} className={variant === "carousel" ? "flex gap-4 overflow-hidden pb-2" : listClass}>
          {Array.from({ length: variant === "carousel" ? 6 : 5 }).map((_, i) => (
            <MovieCardSkeleton key={i} className={itemClass} />
          ))}
        </div>
      )}

      {!loading && error && (
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-4 rounded-xl border border-red-900/50 bg-red-950/20 p-5 sm:flex-row sm:items-center"
        >
          <div className="flex items-start gap-3">
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-400" aria-hidden="true" />
            <div>
              <p className="text-sm font-semibold text-white">Could not load {TITLE}</p>
              <p className="mt-0.5 text-xs text-zinc-300">{error}</p>
            </div>
          </div>
          <Button variant="secondary" size="sm" onClick={() => setNonce((n) => n + 1)} aria-label={`Retry ${TITLE}`}>
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Retry
          </Button>
        </div>
      )}

      {!loading && !error && (
        <ul
          aria-label={`${TITLE} movie list`}
          tabIndex={variant === "carousel" ? 0 : undefined}
          className={listClass}
        >
          {movies.map((m) => (
            <li key={m.id} className={itemClass}>
              <MovieCardView
                href={catalogueMoviePath(m.id)}
                title={m.title}
                posterSrc={m.posterUrl}
                year={yearOf(m.releaseDate)}
                badge="Added by VH Movie"
                unoptimized
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
