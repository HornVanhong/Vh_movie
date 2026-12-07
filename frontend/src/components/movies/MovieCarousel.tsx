"use client";

import Link from "next/link";
import { useRef } from "react";
import { AlertCircle, ChevronLeft, ChevronRight, Film, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { MovieCard, MovieCardSkeleton } from "@/components/movies/MovieCard";
import type { CollectionType, MovieSummaryDto } from "@/types/movie";

interface MovieCarouselProps {
  title: string;
  subtitle: string;
  collection: CollectionType;
  movies: MovieSummaryDto[];
  loading: boolean;
  error: string | null;
  onRetry: () => void;
}

export function MovieCarousel({
  title,
  subtitle,
  collection,
  movies,
  loading,
  error,
  onRetry,
}: MovieCarouselProps) {
  const railRef = useRef<HTMLDivElement>(null);

  const scrollByAmount = (direction: "left" | "right") => {
    const rail = railRef.current;
    if (!rail) return;
    const distance = Math.max(rail.clientWidth * 0.75, 320);
    rail.scrollBy({
      left: direction === "left" ? -distance : distance,
      behavior: "smooth",
    });
  };

  return (
    <section aria-labelledby={`heading-${collection}`} className="space-y-4">
      <div className="flex items-end justify-between gap-4">
        <div>
          <h2 id={`heading-${collection}`} className="text-xl font-bold tracking-tight text-white sm:text-2xl">
            {title}
          </h2>
          <p className="mt-0.5 text-xs text-zinc-400 sm:text-sm">{subtitle}</p>
        </div>

        <div className="flex items-center gap-2">
          {!loading && !error && movies.length > 0 && (
            <div className="hidden sm:flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => scrollByAmount("left")}
                aria-label={`Scroll ${title} left`}
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-zinc-800 bg-zinc-900 text-zinc-300 transition-colors hover:border-zinc-700 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                onClick={() => scrollByAmount("right")}
                aria-label={`Scroll ${title} right`}
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-zinc-800 bg-zinc-900 text-zinc-300 transition-colors hover:border-zinc-700 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
          )}

          <Link
            href={`/discover?collection=${collection}`}
            className="shrink-0 whitespace-nowrap text-xs font-semibold text-red-400 transition-colors hover:text-red-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded sm:text-sm"
          >
            Browse all →
          </Link>
        </div>
      </div>

      {loading && (
        <div
          aria-busy="true"
          aria-label={`Loading ${title}`}
          className="flex gap-4 overflow-hidden pb-2"
        >
          {Array.from({ length: 6 }).map((_, index) => (
            <MovieCardSkeleton
              key={index}
              className="w-[150px] shrink-0 sm:w-[175px] md:w-[190px]"
            />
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
              <p className="text-sm font-semibold text-white">
                Could not load {title}
              </p>
              <p className="mt-0.5 text-xs text-zinc-300">{error}</p>
            </div>
          </div>
          <Button variant="secondary" size="sm" onClick={onRetry}>
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Retry
          </Button>
        </div>
      )}

      {!loading && !error && movies.length === 0 && (
        <div className="flex items-center gap-3 rounded-xl border border-zinc-800 bg-zinc-900/50 p-6 text-sm text-zinc-400">
          <Film className="h-5 w-5 shrink-0 text-zinc-500" aria-hidden="true" />
          <span>No movies available in {title} right now.</span>
        </div>
      )}

      {!loading && !error && movies.length > 0 && (
        <div
          ref={railRef}
          tabIndex={0}
          aria-label={`${title} movie list`}
          className="flex gap-4 overflow-x-auto pb-3 pt-1 scroll-smooth snap-x focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded-xl"
        >
          {movies.map((movie) => (
            <MovieCard
              key={movie.tmdbMovieId}
              movie={movie}
              className="w-[150px] shrink-0 snap-start sm:w-[175px] md:w-[190px]"
            />
          ))}
        </div>
      )}
    </section>
  );
}
