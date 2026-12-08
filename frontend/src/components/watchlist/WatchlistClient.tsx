"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { AlertCircle, Bookmark, RefreshCw, Trash2 } from "lucide-react";
import { PosterPlaceholder } from "@/components/movies/PosterPlaceholder";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/context/auth-context";
import { ApiClientError } from "@/lib/api-client";
import { moviePagePath } from "@/lib/catalogue-api";
import { getTmdbImageUrl } from "@/lib/tmdb-images";
import { fetchWatchlist, removeFromWatchlist } from "@/lib/watchlist-api";
import type { PagedResponse } from "@/types/api";
import type { MovieRef } from "@/types/catalogue";
import type { WatchlistItemDto } from "@/types/watchlist";

/** TMDB items keep their TMDB link; catalogue items link to `/movies/custom/{id}` (FR-040). */
function refOf(item: WatchlistItemDto): MovieRef {
  return item.movieSource === "CATALOGUE" && item.catalogueMovieId
    ? { source: "CATALOGUE", id: item.catalogueMovieId }
    : { source: "TMDB", id: item.tmdbMovieId ?? 0 };
}

function WatchlistCard({
  item,
  removing,
  onRemove,
}: {
  item: WatchlistItemDto;
  removing: boolean;
  onRemove: (item: WatchlistItemDto) => void;
}) {
  const [imgError, setImgError] = useState(false);
  const isCatalogue = item.movieSource === "CATALOGUE";
  const posterUrl = imgError
    ? null
    : isCatalogue
      ? item.posterUrl
      : getTmdbImageUrl(item.posterPath, "w342");
  const href = moviePagePath(refOf(item));

  return (
    <article className="group flex flex-col overflow-hidden rounded-xl border border-zinc-800/80 bg-zinc-900/70 transition-colors hover:border-zinc-700">
      <Link
        href={href}
        aria-label={`${item.movieTitle} poster`}
        className="relative aspect-[2/3] w-full overflow-hidden bg-zinc-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
      >
        {posterUrl ? (
          <Image
            src={posterUrl}
            alt={`${item.movieTitle} poster`}
            fill
            sizes="(max-width: 640px) 50vw, (max-width: 1024px) 25vw, 200px"
            unoptimized={isCatalogue}
            onError={() => setImgError(true)}
            className="object-cover transition-transform duration-300 group-hover:scale-105"
          />
        ) : (
          <PosterPlaceholder
            title={item.movieTitle}
            decorative
            className="text-zinc-500"
            iconClassName="h-9 w-9"
          />
        )}
      </Link>

      <div className="flex flex-1 flex-col justify-between gap-3 p-3.5">
        <div>
          <Link
            href={href}
            className="line-clamp-2 text-sm font-semibold text-white transition-colors hover:text-red-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded"
          >
            {item.movieTitle}
          </Link>
          <p className="mt-1 text-xs text-zinc-400">
            {item.releaseYear ?? "Release year unavailable"}
          </p>
        </div>

        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={removing}
          onClick={() => onRemove(item)}
          aria-label={`Remove ${item.movieTitle} from watchlist`}
          className="w-full"
        >
          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
          <span>{removing ? "Removing..." : "Remove"}</span>
        </Button>
      </div>
    </article>
  );
}

export function WatchlistClient() {
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PagedResponse<WatchlistItemDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [removingId, setRemovingId] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);
  const wasAuthenticatedRef = useRef(false);

  if (user) {
    wasAuthenticatedRef.current = true;
  }

  useEffect(() => {
    if (!authLoading && !user && !wasAuthenticatedRef.current) {
      router.replace("/login?next=/watchlist");
    }
  }, [authLoading, user, router]);

  const loadWatchlist = useCallback(
    async (targetPage: number, signal?: AbortSignal) => {
      if (!user) return;
      setLoading(true);
      setError(null);
      try {
        const res = await fetchWatchlist(targetPage, 20, signal);
        setData(res);
      } catch (err) {
        if ((err as Error).name === "AbortError") return;
        if (err instanceof ApiClientError && err.status === 401) {
          router.replace("/login?next=/watchlist");
          return;
        }
        setError(err instanceof Error ? err.message : "Failed to load watchlist.");
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [user, router]
  );

  useEffect(() => {
    if (authLoading || !user) return;
    const controller = new AbortController();
    void loadWatchlist(page, controller.signal);
    return () => controller.abort();
  }, [authLoading, user, page, reloadNonce, loadWatchlist]);

  const handleRemove = async (item: WatchlistItemDto) => {
    setRemovingId(item.id);
    setError(null);
    try {
      await removeFromWatchlist(refOf(item));
      setReloadNonce((n) => n + 1);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Could not remove movie from watchlist."
      );
    } finally {
      setRemovingId(null);
    }
  };

  if (authLoading || !user) {
    return (
      <div
        aria-busy="true"
        aria-label="Loading watchlist"
        className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8"
      >
        <div className="mb-6 h-8 w-48">
          <Skeleton className="h-full w-full" />
        </div>
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5">
          {Array.from({ length: 5 }).map((_, i) => (
            <Skeleton key={i} className="aspect-[2/3] w-full rounded-xl" />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-7xl space-y-6 px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col gap-2 border-b border-zinc-800 pb-6 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-white">Your Watchlist</h1>
          <p className="mt-1 text-sm text-zinc-400">
            Movies saved to watch later for {user.displayName}.
          </p>
        </div>
        {data && (
          <p className="text-sm font-medium text-zinc-300">
            {data.totalItems} {data.totalItems === 1 ? "movie" : "movies"} saved
          </p>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-4 rounded-xl border border-red-500/30 bg-red-950/30 p-4 text-sm text-red-200 sm:flex-row sm:items-center"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle className="h-4 w-4 shrink-0 text-red-400" aria-hidden="true" />
            <span>{error}</span>
          </div>
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={() => setReloadNonce((n) => n + 1)}
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Try Again
          </Button>
        </div>
      )}

      {loading && !data ? (
        <div
          aria-busy="true"
          className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5"
        >
          {Array.from({ length: 5 }).map((_, i) => (
            <Skeleton key={i} className="aspect-[2/3] w-full rounded-xl" />
          ))}
        </div>
      ) : data && data.items.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-2xl border border-zinc-800 bg-zinc-900/50 px-6 py-16 text-center">
          <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-full border border-zinc-700 bg-zinc-900 text-zinc-400">
            <Bookmark className="h-6 w-6" aria-hidden="true" />
          </div>
          <h2 className="text-xl font-semibold text-white">Your watchlist is empty</h2>
          <p className="mt-2 max-w-md text-sm text-zinc-400">
            Browse trending, popular, and curated genres to save titles you want to watch.
          </p>
          <Link
            href="/discover"
            className="mt-6 inline-flex h-10 items-center rounded-lg bg-red-600 px-5 text-sm font-semibold text-white transition-colors hover:bg-red-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            Explore movies
          </Link>
        </div>
      ) : data ? (
        <>
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5">
            {data.items.map((item) => (
              <WatchlistCard
                key={item.id}
                item={item}
                removing={removingId === item.id}
                onRemove={handleRemove}
              />
            ))}
          </div>

          <PaginationControls
            page={data.page}
            totalPages={data.totalPages}
            onPageChange={setPage}
            disabled={loading}
          />
        </>
      ) : null}
    </div>
  );
}
