"use client";

import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import { Star } from "lucide-react";
import { PosterPlaceholder } from "@/components/movies/PosterPlaceholder";
import { Skeleton } from "@/components/ui/skeleton";
import { formatRating, getReleaseYear, getTmdbImageUrl } from "@/lib/tmdb-images";
import type { MovieSummaryDto } from "@/types/movie";

interface MovieCardViewProps {
  href: string;
  title: string;
  posterSrc: string | null;
  year: string | number | null;
  /** TMDB vote average already formatted; omitted for catalogue entries. */
  rating?: string | null;
  /** Short text badge, e.g. "Added by VH Movie". */
  badge?: string;
  /** Backend-served images skip `/_next/image` so it never re-fetches them (SPEC-007 §2.12). */
  unoptimized?: boolean;
  className?: string;
}

/** Presentational poster card shared by TMDB and VH Movie catalogue cards (SPEC-007 §2.12, DRY). */
export function MovieCardView({
  href,
  title,
  posterSrc,
  year,
  rating,
  badge,
  unoptimized = false,
  className = "",
}: MovieCardViewProps) {
  const [imgError, setImgError] = useState(false);
  const posterUrl = imgError ? null : posterSrc;
  const accessibleName = [
    title,
    year ? String(year) : null,
    rating ? `TMDB rating ${rating} out of 10` : null,
    badge ?? null,
  ]
    .filter(Boolean)
    .join(", ");

  return (
    <Link
      href={href}
      aria-label={accessibleName}
      className={`group block rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 focus-visible:ring-offset-2 focus-visible:ring-offset-zinc-950 ${className}`}
    >
      <div className="relative aspect-[2/3] w-full overflow-hidden rounded-xl border border-zinc-800/80 bg-zinc-900 shadow-lg transition-all duration-300 group-hover:-translate-y-1 group-hover:border-zinc-700 group-hover:shadow-red-950/20">
        {posterUrl ? (
          <Image
            src={posterUrl}
            alt={`${title} poster`}
            fill
            unoptimized={unoptimized}
            sizes="(max-width: 640px) 45vw, (max-width: 1024px) 25vw, 190px"
            onError={() => setImgError(true)}
            className="object-cover transition-transform duration-300 group-hover:scale-105"
          />
        ) : (
          <PosterPlaceholder
            title={title}
            decorative
            className="bg-gradient-to-b from-zinc-800/60 to-zinc-950 px-3 text-center text-zinc-500"
            iconClassName="h-8 w-8 text-zinc-600"
          />
        )}

        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-gradient-to-t from-zinc-950/90 via-transparent to-transparent opacity-60 transition-opacity duration-300 group-hover:opacity-90"
        />

        {rating && (
          <span
            aria-label={`TMDB rating ${rating} out of 10`}
            className="absolute right-2 top-2 inline-flex items-center gap-1 rounded-md border border-zinc-700/80 bg-zinc-950/85 px-2 py-0.5 text-xs font-semibold text-amber-400 backdrop-blur-sm"
          >
            <Star className="h-3 w-3 fill-amber-400 text-amber-400" aria-hidden="true" />
            {rating}
          </span>
        )}

        {badge && (
          <span
            aria-hidden="true"
            className="absolute left-2 top-2 rounded-md border border-red-500/40 bg-zinc-950/85 px-2 py-0.5 text-[11px] font-semibold text-red-200 backdrop-blur-sm"
          >
            {badge}
          </span>
        )}
      </div>

      <div className="mt-2.5 space-y-0.5 px-0.5">
        <h3 className="truncate text-sm font-semibold text-zinc-100 transition-colors group-hover:text-white">
          {title}
        </h3>
        <p className="text-xs text-zinc-400">{year ?? "Release TBA"}</p>
      </div>
    </Link>
  );
}

interface MovieCardProps {
  movie: MovieSummaryDto;
  className?: string;
}

/** TMDB movie card. */
export function MovieCard({ movie, className = "" }: MovieCardProps) {
  return (
    <MovieCardView
      href={`/movies/${movie.tmdbMovieId}`}
      title={movie.title}
      posterSrc={getTmdbImageUrl(movie.posterPath, "w500")}
      year={getReleaseYear(movie.releaseDate)}
      rating={formatRating(movie.voteAverage)}
      className={className}
    />
  );
}

export function MovieCardSkeleton({ className = "" }: { className?: string }) {
  return (
    <div className={className} aria-hidden="true">
      <Skeleton className="aspect-[2/3] w-full rounded-xl" />
      <Skeleton className="mt-2.5 h-4 w-4/5" />
      <Skeleton className="mt-1.5 h-3 w-1/3" />
    </div>
  );
}
