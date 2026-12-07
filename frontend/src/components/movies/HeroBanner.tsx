"use client";

import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import { Compass, Info, Sparkles, Star } from "lucide-react";
import { Skeleton } from "@/components/ui/skeleton";
import { formatRating, getReleaseYear, getTmdbImageUrl } from "@/lib/tmdb-images";
import type { MovieSummaryDto } from "@/types/movie";

interface HeroBannerProps {
  movies: MovieSummaryDto[];
  loading: boolean;
  error: string | null;
}

export function HeroBanner({ movies, loading, error }: HeroBannerProps) {
  const spotlightPool = movies.slice(0, 3);
  const [selectedIndex, setSelectedIndex] = useState(0);

  if (loading) {
    return (
      <section aria-label="Featured movie loading" aria-busy="true">
        <div className="relative overflow-hidden rounded-2xl border border-zinc-800/80 bg-zinc-900/60 p-8 sm:p-12 lg:min-h-[480px] flex flex-col justify-end">
          <div className="max-w-2xl space-y-4">
            <Skeleton className="h-6 w-32 rounded-full" />
            <Skeleton className="h-12 w-3/4" />
            <Skeleton className="h-4 w-full" />
            <Skeleton className="h-4 w-5/6" />
            <div className="flex gap-3 pt-2">
              <Skeleton className="h-11 w-36 rounded-lg" />
              <Skeleton className="h-11 w-40 rounded-lg" />
            </div>
          </div>
        </div>
      </section>
    );
  }

  const featured = spotlightPool[selectedIndex] ?? spotlightPool[0];

  if (!featured) {
    return (
      <section
        aria-label="Movie discovery introduction"
        className="relative overflow-hidden rounded-2xl border border-zinc-800 bg-gradient-to-br from-zinc-900 via-[#111114] to-zinc-950 p-8 sm:p-12"
      >
        <div className="max-w-2xl space-y-5">
          <div className="inline-flex items-center gap-2 rounded-full border border-red-500/30 bg-red-500/10 px-3 py-1 text-xs font-medium text-red-400">
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Movie Discovery Platform</span>
          </div>
          <h1 className="text-3xl font-bold tracking-tight text-white sm:text-5xl">
            Discover films worth watching.
          </h1>
          <p className="text-base leading-relaxed text-zinc-300">
            {error
              ? "Featured spotlight is temporarily unavailable. Use the retry controls below or explore the catalogue."
              : "Browse trending, popular, top-rated, and upcoming movies across every genre."}
          </p>
          <Link
            href="/discover"
            className="inline-flex h-11 items-center gap-2 rounded-lg bg-red-600 px-6 text-sm font-semibold text-white transition-colors hover:bg-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            <Compass className="h-4 w-4" aria-hidden="true" />
            Browse Catalogue
          </Link>
        </div>
      </section>
    );
  }

  const backdropUrl = getTmdbImageUrl(
    featured.backdropPath ?? featured.posterPath,
    "w1280"
  );
  const releaseYear = getReleaseYear(featured.releaseDate);
  const rating = formatRating(featured.voteAverage);

  return (
    <section
      aria-label={`Featured movie: ${featured.title}`}
      className="relative overflow-hidden rounded-2xl border border-zinc-800/80 bg-zinc-950 shadow-2xl"
    >
      <div className="relative flex min-h-[420px] flex-col justify-end sm:min-h-[480px] lg:min-h-[520px]">
        {backdropUrl && (
          <Image
            src={backdropUrl}
            alt={`${featured.title} backdrop`}
            fill
            priority
            sizes="(max-width: 1280px) 100vw, 1280px"
            className="object-cover object-center transition-opacity duration-500"
          />
        )}

        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-r from-zinc-950 via-zinc-950/80 to-zinc-950/20"
        />
        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-t from-[#09090B] via-zinc-950/40 to-transparent"
        />

        <div className="relative z-10 flex flex-col justify-between gap-6 p-6 sm:p-10 lg:flex-row lg:items-end lg:p-12">
          <div className="max-w-2xl space-y-4">
            <div className="flex flex-wrap items-center gap-2.5">
              <span className="inline-flex items-center gap-1.5 rounded-full border border-red-500/40 bg-red-600/20 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-red-300 backdrop-blur-sm">
                <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                Trending Spotlight
              </span>
              {releaseYear && (
                <span className="rounded-md border border-zinc-700/80 bg-zinc-900/80 px-2.5 py-0.5 text-xs font-medium text-zinc-200 backdrop-blur-sm">
                  {releaseYear}
                </span>
              )}
              {rating && (
                <span className="inline-flex items-center gap-1 rounded-md border border-zinc-700/80 bg-zinc-900/80 px-2.5 py-0.5 text-xs font-semibold text-amber-400 backdrop-blur-sm">
                  <Star className="h-3.5 w-3.5 fill-amber-400" aria-hidden="true" />
                  {rating}
                </span>
              )}
            </div>

            <h1 className="text-3xl font-bold tracking-tight text-white sm:text-5xl">
              {featured.title}
            </h1>

            {featured.overview && (
              <p className="line-clamp-3 text-sm leading-relaxed text-zinc-200 sm:text-base">
                {featured.overview}
              </p>
            )}

            <div className="flex flex-wrap items-center gap-3 pt-1">
              <Link
                href={`/movies/${featured.tmdbMovieId}`}
                className="inline-flex h-11 items-center gap-2 rounded-lg bg-red-600 px-6 text-sm font-semibold text-white shadow-lg shadow-red-950/40 transition-colors hover:bg-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <Info className="h-4 w-4" aria-hidden="true" />
                View Details
              </Link>
              <Link
                href="/discover"
                className="inline-flex h-11 items-center gap-2 rounded-lg border border-zinc-700 bg-zinc-900/85 px-5 text-sm font-semibold text-zinc-100 backdrop-blur-sm transition-colors hover:bg-zinc-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <Compass className="h-4 w-4" aria-hidden="true" />
                Explore Catalogue
              </Link>
            </div>
          </div>

          {spotlightPool.length > 1 && (
            <div
              role="group"
              aria-label="Featured spotlight selector"
              className="flex items-center gap-2 self-start lg:self-end"
            >
              {spotlightPool.map((item, idx) => {
                const active = idx === selectedIndex;
                return (
                  <button
                    key={item.tmdbMovieId}
                    type="button"
                    onClick={() => setSelectedIndex(idx)}
                    aria-label={`Spotlight ${idx + 1}: ${item.title}`}
                    aria-pressed={active}
                    className={`h-2.5 rounded-full transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                      active ? "w-8 bg-red-500" : "w-2.5 bg-zinc-600 hover:bg-zinc-400"
                    }`}
                  />
                );
              })}
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
