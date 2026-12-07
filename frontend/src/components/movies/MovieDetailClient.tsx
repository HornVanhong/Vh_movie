"use client";

import Image from "next/image";
import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import {
  AlertCircle,
  ArrowLeft,
  Calendar,
  Clock,
  Film,
  Play,
  RefreshCw,
  Star,
  User,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { TrailerModal, getSafeTrailers } from "@/components/movies/TrailerModal";
import { MovieReviewsSection } from "@/components/reviews/MovieReviewsSection";
import { WatchlistButton } from "@/components/watchlist/WatchlistButton";
import { ApiClientError } from "@/lib/api-client";
import { fetchMovieDetail } from "@/lib/movies-api";
import {
  formatRating,
  formatReleaseDate,
  formatRuntime,
  getTmdbImageUrl,
} from "@/lib/tmdb-images";
import type { CastMemberDto, MovieDetailDto } from "@/types/movie";

interface MovieDetailClientProps {
  rawId: string;
}

function CastCard({ member }: { member: CastMemberDto }) {
  const [imgError, setImgError] = useState(false);
  const profileUrl = imgError ? null : getTmdbImageUrl(member.profilePath, "w185");

  return (
    <div className="overflow-hidden rounded-xl border border-zinc-800/80 bg-zinc-900/70">
      <div className="relative aspect-[3/4] w-full bg-zinc-900">
        {profileUrl ? (
          <Image
            src={profileUrl}
            alt={member.name}
            fill
            sizes="(max-width: 640px) 40vw, 160px"
            onError={() => setImgError(true)}
            className="object-cover"
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center bg-zinc-900 text-zinc-600">
            <User className="h-10 w-10" aria-hidden="true" />
          </div>
        )}
      </div>
      <div className="space-y-0.5 p-3">
        <p className="truncate text-sm font-semibold text-zinc-100">{member.name}</p>
        {member.character && (
          <p className="truncate text-xs text-zinc-400">{member.character}</p>
        )}
      </div>
    </div>
  );
}

function MovieDetailSkeleton() {
  return (
    <div
      aria-busy="true"
      aria-label="Loading movie details"
      className="mx-auto max-w-7xl space-y-10 px-4 py-8 sm:px-6 lg:px-8"
    >
      <Skeleton className="h-[360px] w-full rounded-2xl sm:h-[440px]" />
      <div className="grid gap-8 md:grid-cols-[240px_1fr]">
        <Skeleton className="aspect-[2/3] w-48 rounded-2xl md:w-full" />
        <div className="space-y-4">
          <Skeleton className="h-10 w-2/3" />
          <Skeleton className="h-5 w-1/3" />
          <Skeleton className="h-24 w-full" />
          <div className="flex gap-3">
            <Skeleton className="h-11 w-36 rounded-lg" />
          </div>
        </div>
      </div>
    </div>
  );
}

export function MovieDetailClient({ rawId }: MovieDetailClientProps) {
  const isValidId = /^\d+$/.test(rawId) && Number(rawId) > 0;
  const movieId = isValidId ? Number(rawId) : null;

  const [movie, setMovie] = useState<MovieDetailDto | null>(null);
  const [loading, setLoading] = useState(isValidId);
  const [notFound, setNotFound] = useState(!isValidId);
  const [error, setError] = useState<string | null>(null);
  const [posterError, setPosterError] = useState(false);
  const [backdropError, setBackdropError] = useState(false);
  const [trailerOpen, setTrailerOpen] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  const trailerButtonRef = useRef<HTMLButtonElement>(null);

  const loadMovie = useCallback(
    async (signal?: AbortSignal) => {
      if (!movieId) {
        setNotFound(true);
        setLoading(false);
        return;
      }

      setLoading(true);
      setNotFound(false);
      setError(null);
      setPosterError(false);
      setBackdropError(false);

      try {
        const detail = await fetchMovieDetail(movieId, signal);
        setMovie(detail);
        setLoading(false);
      } catch (err) {
        if (err instanceof DOMException && err.name === "AbortError") {
          return;
        }
        setLoading(false);
        if (err instanceof ApiClientError && err.status === 404) {
          setNotFound(true);
          return;
        }
        setError(
          err instanceof Error && err.message
            ? err.message
            : "Could not load movie details right now."
        );
      }
    },
    [movieId]
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadMovie(controller.signal);
    return () => controller.abort();
  }, [loadMovie, reloadNonce]);

  if (loading) {
    return <MovieDetailSkeleton />;
  }

  if (notFound) {
    return (
      <div className="mx-auto flex max-w-xl flex-col items-center justify-center px-4 py-24 text-center">
        <Film className="h-12 w-12 text-zinc-600" aria-hidden="true" />
        <p className="mt-4 text-xs font-semibold uppercase tracking-widest text-red-500">
          404 · Not Found
        </p>
        <h1 className="mt-2 text-3xl font-bold text-white">Movie not found</h1>
        <p className="mt-2 text-sm text-zinc-400">
          We could not find a movie matching this identifier.
        </p>
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <Link
            href="/discover"
            className="inline-flex h-10 items-center rounded-lg bg-red-600 px-5 text-sm font-semibold text-white hover:bg-red-700"
          >
            Browse Catalogue
          </Link>
          <Link
            href="/"
            className="inline-flex h-10 items-center rounded-lg border border-zinc-700 px-5 text-sm font-semibold text-zinc-200 hover:bg-zinc-900"
          >
            Return Home
          </Link>
        </div>
      </div>
    );
  }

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
              <h1 className="text-base font-semibold text-white">
                Could not load movie details
              </h1>
              <p className="mt-1 text-sm text-zinc-300">
                {error ?? "Movie catalogue temporarily unavailable"}
              </p>
            </div>
          </div>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => setReloadNonce((n) => n + 1)}
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Retry
          </Button>
        </div>
      </div>
    );
  }

  const backdropUrl = backdropError
    ? null
    : getTmdbImageUrl(movie.backdropPath ?? movie.posterPath, "w1280");
  const posterUrl = posterError ? null : getTmdbImageUrl(movie.posterPath, "w500");
  const rating = formatRating(movie.voteAverage);
  const releaseFormatted = formatReleaseDate(movie.releaseDate);
  const runtimeFormatted = formatRuntime(movie.runtimeMinutes);
  const safeTrailers = getSafeTrailers(movie.videos);

  return (
    <article className="pb-16">
      <div className="relative overflow-hidden border-b border-zinc-800/80 bg-zinc-950">
        {backdropUrl && (
          <Image
            src={backdropUrl}
            alt={`${movie.title} backdrop`}
            fill
            priority
            sizes="100vw"
            onError={() => setBackdropError(true)}
            className="object-cover object-center opacity-40"
          />
        )}
        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-t from-[#09090B] via-zinc-950/80 to-zinc-950/60"
        />
        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-r from-[#09090B] via-zinc-950/60 to-transparent"
        />

        <div className="relative z-10 mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
          <Link
            href="/"
            className="mb-6 inline-flex items-center gap-1.5 text-xs font-medium text-zinc-300 transition-colors hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to Discovery
          </Link>

          <div className="grid gap-8 md:grid-cols-[240px_1fr] lg:grid-cols-[280px_1fr] lg:gap-12">
            <div className="mx-auto w-48 shrink-0 sm:w-56 md:mx-0 md:w-full">
              <div className="relative aspect-[2/3] overflow-hidden rounded-2xl border border-zinc-700/80 bg-zinc-900 shadow-2xl">
                {posterUrl ? (
                  <Image
                    src={posterUrl}
                    alt={`${movie.title} poster`}
                    fill
                    priority
                    sizes="(max-width: 768px) 224px, 280px"
                    onError={() => setPosterError(true)}
                    className="object-cover"
                  />
                ) : (
                  <div className="flex h-full w-full flex-col items-center justify-center gap-2 bg-zinc-900 text-zinc-500">
                    <Film className="h-10 w-10" aria-hidden="true" />
                    <span className="text-xs font-medium">No Poster</span>
                  </div>
                )}
              </div>
            </div>

            <div className="flex flex-col justify-center space-y-5">
              <div className="space-y-2">
                <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl lg:text-5xl">
                  {movie.title}
                </h1>
                {movie.tagline && (
                  <p className="text-base italic text-zinc-300">{movie.tagline}</p>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-3 text-xs font-medium text-zinc-200 sm:text-sm">
                {rating && (
                  <span className="inline-flex items-center gap-1.5 rounded-lg border border-amber-500/30 bg-amber-500/10 px-3 py-1 font-semibold text-amber-300">
                    <Star className="h-4 w-4 fill-amber-400 text-amber-400" aria-hidden="true" />
                    <span>{rating} / 10</span>
                    {movie.voteCount !== null && movie.voteCount > 0 && (
                      <span className="text-xs font-normal text-amber-200/80">
                        ({movie.voteCount.toLocaleString()} votes)
                      </span>
                    )}
                  </span>
                )}
                {releaseFormatted && (
                  <span className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900/85 px-3 py-1">
                    <Calendar className="h-3.5 w-3.5 text-zinc-400" aria-hidden="true" />
                    {releaseFormatted}
                  </span>
                )}
                {runtimeFormatted && (
                  <span className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900/85 px-3 py-1">
                    <Clock className="h-3.5 w-3.5 text-zinc-400" aria-hidden="true" />
                    {runtimeFormatted}
                  </span>
                )}
              </div>

              {movie.genres.length > 0 && (
                <div className="flex flex-wrap gap-2">
                  {movie.genres.map((genre) => (
                    <Link
                      key={genre.id}
                      href={`/discover?genreId=${genre.id}`}
                      className="rounded-full border border-zinc-700/80 bg-zinc-900/90 px-3 py-1 text-xs font-medium text-zinc-200 transition-colors hover:border-red-500/60 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                    >
                      {genre.name}
                    </Link>
                  ))}
                </div>
              )}

              <div className="space-y-1.5">
                <h2 className="text-xs font-semibold uppercase tracking-wider text-zinc-400">
                  Overview
                </h2>
                <p className="max-w-3xl text-sm leading-relaxed text-zinc-200 sm:text-base">
                  {movie.overview ?? "No overview is available for this title."}
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-3 pt-1">
                {safeTrailers.length > 0 && (
                  <Button
                    ref={trailerButtonRef}
                    type="button"
                    size="lg"
                    onClick={() => setTrailerOpen(true)}
                  >
                    <Play className="h-4 w-4 fill-white" aria-hidden="true" />
                    Watch Trailer
                  </Button>
                )}
                <WatchlistButton movieId={movie.tmdbMovieId} movieTitle={movie.title} />
              </div>
            </div>
          </div>
        </div>
      </div>

      <section
        aria-labelledby="heading-top-cast"
        className="mx-auto mt-10 max-w-7xl space-y-5 px-4 sm:px-6 lg:px-8"
      >
        <h2 id="heading-top-cast" className="text-xl font-bold text-white sm:text-2xl">
          Top Cast
        </h2>

        {movie.cast.length > 0 ? (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
            {movie.cast.map((member) => (
              <CastCard key={member.id} member={member} />
            ))}
          </div>
        ) : (
          <div className="rounded-xl border border-zinc-800 bg-zinc-900/50 p-6 text-sm text-zinc-400">
            Cast information is not available for this title.
          </div>
        )}
      </section>

      <MovieReviewsSection movieId={movie.tmdbMovieId} movieTitle={movie.title} />

      <TrailerModal
        movieTitle={movie.title}
        videos={movie.videos}
        open={trailerOpen}
        onClose={() => setTrailerOpen(false)}
        returnFocusTo={trailerButtonRef.current}
      />
    </article>
  );
}
