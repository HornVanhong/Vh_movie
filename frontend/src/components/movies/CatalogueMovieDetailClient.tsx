"use client";

import Image from "next/image";
import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { AlertCircle, ArrowLeft, Calendar, Clock, Play, RefreshCw } from "lucide-react";
import { UUID_PATTERN } from "@/components/admin/format";
import { MovieDetailSkeleton } from "@/components/movies/MovieDetailClient";
import { MovieNotFound } from "@/components/movies/MovieNotFound";
import { PosterPlaceholder } from "@/components/movies/PosterPlaceholder";
import { TrailerModal } from "@/components/movies/TrailerModal";
import { MovieReviewsSection } from "@/components/reviews/MovieReviewsSection";
import { Button } from "@/components/ui/button";
import { WatchlistButton } from "@/components/watchlist/WatchlistButton";
import { ApiClientError } from "@/lib/api-client";
import { fetchCatalogueMovie } from "@/lib/catalogue-api";
import { genreLabel } from "@/lib/catalogue-genres";
import { formatReleaseDate, formatRuntime, isSafeYoutubeKey } from "@/lib/tmdb-images";
import type { CatalogueMovieDto } from "@/types/catalogue";
import type { VideoDto } from "@/types/movie";

interface CatalogueMovieDetailClientProps {
  rawId: string;
}

/**
 * Public page of a published VH Movie catalogue entry (FR-037). It shows no TMDB data: no TMDB
 * rating and no cast. Every field is rendered as React text, never as HTML.
 */
export function CatalogueMovieDetailClient({ rawId }: CatalogueMovieDetailClientProps) {
  const validId = UUID_PATTERN.test(rawId);
  const [movie, setMovie] = useState<CatalogueMovieDto | null>(null);
  const [loading, setLoading] = useState(validId);
  const [notFound, setNotFound] = useState(!validId);
  const [error, setError] = useState<string | null>(null);
  const [posterError, setPosterError] = useState(false);
  const [backdropError, setBackdropError] = useState(false);
  const [trailerOpen, setTrailerOpen] = useState(false);
  const [nonce, setNonce] = useState(0);
  const trailerButtonRef = useRef<HTMLButtonElement>(null);

  const load = useCallback(
    async (signal: AbortSignal) => {
      if (!validId) return;
      setLoading(true);
      setNotFound(false);
      setError(null);
      try {
        const detail = await fetchCatalogueMovie(rawId, signal);
        if (signal.aborted) return;
        setMovie(detail);
        setPosterError(false);
        setBackdropError(false);
        setLoading(false);
      } catch (err) {
        if (signal.aborted || (err as Error)?.name === "AbortError") return;
        setLoading(false);
        if (err instanceof ApiClientError && err.status === 404) {
          setNotFound(true);
          return;
        }
        setError(err instanceof Error && err.message ? err.message : "Could not load movie details right now.");
      }
    },
    [rawId, validId]
  );

  useEffect(() => {
    const controller = new AbortController();
    void load(controller.signal);
    return () => controller.abort();
  }, [load, nonce]);

  if (loading) return <MovieDetailSkeleton />;
  if (notFound) return <MovieNotFound />;

  if (error || !movie) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16 sm:px-6">
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-4 rounded-2xl border border-red-900/50 bg-red-950/20 p-6 sm:flex-row sm:items-center"
        >
          <div className="flex items-start gap-3">
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-400" aria-hidden="true" />
            <div>
              <h1 className="text-base font-semibold text-white">Could not load movie details</h1>
              <p className="mt-1 text-sm text-zinc-300">{error ?? "Please try again."}</p>
            </div>
          </div>
          <Button variant="secondary" size="sm" onClick={() => setNonce((n) => n + 1)}>
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Retry
          </Button>
        </div>
      </div>
    );
  }

  const posterUrl = posterError ? null : movie.posterUrl;
  const backdropUrl = backdropError ? null : movie.backdropUrl;
  const release = formatReleaseDate(movie.releaseDate);
  const runtime = formatRuntime(movie.runtimeMinutes);
  const trailers: VideoDto[] =
    movie.trailerYoutubeKey && isSafeYoutubeKey(movie.trailerYoutubeKey)
      ? [
          {
            id: movie.trailerYoutubeKey,
            name: `${movie.title} trailer`,
            site: "YouTube",
            key: movie.trailerYoutubeKey,
            type: "Trailer",
            official: false,
          },
        ]
      : [];

  return (
    <article className="pb-16">
      <div className="relative overflow-hidden border-b border-zinc-800/80 bg-zinc-950">
        {backdropUrl && (
          <Image
            src={backdropUrl}
            alt=""
            fill
            priority
            unoptimized
            sizes="100vw"
            onError={() => setBackdropError(true)}
            className="object-cover object-center opacity-40"
          />
        )}
        <div aria-hidden="true" className="absolute inset-0 bg-gradient-to-t from-[#09090B] via-zinc-950/80 to-zinc-950/60" />
        <div aria-hidden="true" className="absolute inset-0 bg-gradient-to-r from-[#09090B] via-zinc-950/60 to-transparent" />

        <div className="relative z-10 mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
          <Link
            href="/"
            className="mb-6 inline-flex items-center gap-1.5 rounded text-xs font-medium text-zinc-300 transition-colors hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to Discovery
          </Link>

          <div className="grid gap-8 md:grid-cols-[240px_1fr] lg:grid-cols-[280px_1fr] lg:gap-12">
            <figure className="mx-auto w-48 shrink-0 sm:w-56 md:mx-0 md:w-full">
              <div className="relative aspect-[2/3] overflow-hidden rounded-2xl border border-zinc-700/80 bg-zinc-900 shadow-2xl">
                {posterUrl ? (
                  <Image
                    src={posterUrl}
                    alt={`${movie.title} poster`}
                    fill
                    priority
                    unoptimized
                    sizes="(max-width: 768px) 224px, 280px"
                    onError={() => setPosterError(true)}
                    className="object-cover"
                  />
                ) : (
                  <PosterPlaceholder title={movie.title} className="bg-zinc-900 text-zinc-500" iconClassName="h-10 w-10" />
                )}
              </div>
              {movie.posterUrl && movie.posterCredit && (
                <figcaption className="mt-2 text-xs text-zinc-400">Poster: {movie.posterCredit}</figcaption>
              )}
            </figure>

            <div className="flex min-w-0 flex-col justify-center space-y-5">
              <div className="space-y-3">
                <span className="inline-flex rounded-full border border-red-500/40 bg-red-500/10 px-3 py-1 text-xs font-semibold text-red-200">
                  Added by VH Movie
                </span>
                <h1 className="break-words text-3xl font-bold tracking-tight text-white sm:text-4xl lg:text-5xl">
                  {movie.title}
                </h1>
              </div>

              {(release || runtime) && (
                <div className="flex flex-wrap items-center gap-3 text-xs font-medium text-zinc-200 sm:text-sm">
                  {release && (
                    <span className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900/85 px-3 py-1">
                      <Calendar className="h-3.5 w-3.5 text-zinc-400" aria-hidden="true" />
                      {release}
                    </span>
                  )}
                  {runtime && (
                    <span className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900/85 px-3 py-1">
                      <Clock className="h-3.5 w-3.5 text-zinc-400" aria-hidden="true" />
                      {runtime}
                    </span>
                  )}
                </div>
              )}

              {movie.genres.length > 0 && (
                <ul aria-label="Genres" className="flex flex-wrap gap-2">
                  {movie.genres.map((g) => (
                    <li key={g} className="rounded-full border border-zinc-700/80 bg-zinc-900/90 px-3 py-1 text-xs font-medium text-zinc-200">
                      {genreLabel(g)}
                    </li>
                  ))}
                </ul>
              )}

              <div className="space-y-1.5">
                <h2 className="text-xs font-semibold uppercase tracking-wider text-zinc-400">Overview</h2>
                <p className="max-w-3xl whitespace-pre-line break-words text-sm leading-relaxed text-zinc-200 sm:text-base">
                  {movie.overview ?? "No overview is available for this title."}
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-3 pt-1">
                {trailers.length > 0 && (
                  <Button ref={trailerButtonRef} type="button" size="lg" onClick={() => setTrailerOpen(true)}>
                    <Play className="h-4 w-4 fill-white" aria-hidden="true" />
                    Watch Trailer
                  </Button>
                )}
                <WatchlistButton movie={{ source: "CATALOGUE", id: movie.id }} movieTitle={movie.title} />
              </div>

              {movie.backdropUrl && movie.backdropCredit && (
                <p className="text-xs text-zinc-400">Backdrop: {movie.backdropCredit}</p>
              )}
            </div>
          </div>
        </div>
      </div>

      <MovieReviewsSection movie={{ source: "CATALOGUE", id: movie.id }} movieTitle={movie.title} />

      <TrailerModal
        movieTitle={movie.title}
        videos={trailers}
        open={trailerOpen}
        onClose={() => setTrailerOpen(false)}
        returnFocusTo={trailerButtonRef.current}
      />
    </article>
  );
}
