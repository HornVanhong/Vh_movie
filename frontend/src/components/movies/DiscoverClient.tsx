"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { AlertCircle, Film, RefreshCw, SlidersHorizontal, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { MovieCard, MovieCardSkeleton } from "@/components/movies/MovieCard";
import { PaginationControls } from "@/components/movies/PaginationControls";
import {
  discoverMovies,
  fetchMovieCollection,
  fetchMovieGenres,
} from "@/lib/movies-api";
import type {
  CollectionType,
  DiscoverSortBy,
  GenreDto,
  MovieSummaryDto,
} from "@/types/movie";

const COLLECTIONS: ReadonlyArray<{ key: CollectionType; label: string }> = [
  { key: "trending", label: "Trending" },
  { key: "popular", label: "Popular" },
  { key: "top-rated", label: "Top Rated" },
  { key: "upcoming", label: "Upcoming" },
];

const SORT_OPTIONS: ReadonlyArray<{ value: DiscoverSortBy; label: string }> = [
  { value: "popularity.desc", label: "Most Popular" },
  { value: "vote_average.desc", label: "Highest Rated" },
  { value: "primary_release_date.desc", label: "Newest Releases" },
  { value: "revenue.desc", label: "Highest Revenue" },
];

function parsePositiveInt(raw: string | null): number | null {
  if (!raw || !/^\d+$/.test(raw.trim())) return null;
  const val = Number(raw.trim());
  return Number.isSafeInteger(val) && val > 0 ? val : null;
}

function parseCollection(raw: string | null): CollectionType | null {
  if (!raw) return null;
  const match = COLLECTIONS.find((c) => c.key === raw.trim().toLowerCase());
  return match ? match.key : null;
}

function parseSortBy(raw: string | null): DiscoverSortBy {
  const match = SORT_OPTIONS.find((s) => s.value === raw);
  return match ? match.value : "popularity.desc";
}

export function DiscoverClient() {
  const router = useRouter();
  const searchParams = useSearchParams();

  const [collection, setCollection] = useState<CollectionType | null>(() =>
    parseCollection(searchParams.get("collection"))
  );
  const [genreId, setGenreId] = useState<number | null>(() =>
    parsePositiveInt(searchParams.get("genreId"))
  );
  const [yearInput, setYearInput] = useState<string>(
    () => searchParams.get("year") ?? ""
  );
  const [sortBy, setSortBy] = useState<DiscoverSortBy>(() =>
    parseSortBy(searchParams.get("sortBy"))
  );
  const [page, setPage] = useState<number>(
    () => parsePositiveInt(searchParams.get("page")) ?? 1
  );

  const [genres, setGenres] = useState<GenreDto[]>([]);
  const [movies, setMovies] = useState<MovieSummaryDto[]>([]);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  const abortRef = useRef<AbortController | null>(null);
  const routerRef = useRef(router);
  routerRef.current = router;
  const lastSyncedQsRef = useRef<string | null>(null);

  useEffect(() => {
    const currentQs = searchParams.toString();
    if (lastSyncedQsRef.current === currentQs) {
      return;
    }
    lastSyncedQsRef.current = currentQs;
    const nextCol = parseCollection(searchParams.get("collection"));
    const nextGenre = parsePositiveInt(searchParams.get("genreId"));
    const nextYear = searchParams.get("year") ?? "";
    const nextSort = parseSortBy(searchParams.get("sortBy"));
    const nextPage = parsePositiveInt(searchParams.get("page")) ?? 1;

    setCollection(nextGenre || nextYear ? null : nextCol);
    setGenreId(nextGenre);
    setYearInput(nextYear);
    setSortBy(nextSort);
    setPage(nextPage);
  }, [searchParams]);

  useEffect(() => {
    const controller = new AbortController();
    fetchMovieGenres(controller.signal)
      .then((list) => setGenres(list))
      .catch(() => {
        // Non-blocking: catalogue browsing still works even if genre list fails
      });
    return () => controller.abort();
  }, []);

  const parsedYear = (() => {
    const num = parsePositiveInt(yearInput);
    return num && num >= 1888 && num <= 2100 ? num : null;
  })();

  const syncUrl = useCallback(
    (params: {
      col: CollectionType | null;
      gId: number | null;
      yr: number | null;
      sort: DiscoverSortBy;
      p: number;
    }) => {
      const sp = new URLSearchParams();
      if (params.col) sp.set("collection", params.col);
      if (params.gId) sp.set("genreId", String(params.gId));
      if (params.yr) sp.set("year", String(params.yr));
      if (!params.col && params.sort !== "popularity.desc") {
        sp.set("sortBy", params.sort);
      }
      if (params.p > 1) sp.set("page", String(params.p));
      const qs = sp.toString();
      if (lastSyncedQsRef.current === qs) return;
      lastSyncedQsRef.current = qs;
      routerRef.current.replace(qs ? `/discover?${qs}` : "/discover", { scroll: false });
    },
    []
  );

  useEffect(() => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    syncUrl({
      col: collection,
      gId: genreId,
      yr: parsedYear,
      sort: sortBy,
      p: page,
    });

    setLoading(true);
    setError(null);

    const request = collection
      ? fetchMovieCollection(collection, page, controller.signal)
      : discoverMovies(
          { genreId, year: parsedYear, sortBy, page },
          controller.signal
        );

    request
      .then((res) => {
        setMovies(res.items);
        setTotalItems(res.totalItems);
        setTotalPages(res.totalPages);
        setLoading(false);
      })
      .catch((err) => {
        if (err instanceof DOMException && err.name === "AbortError") {
          return;
        }
        setMovies([]);
        setLoading(false);
        setError(
          err instanceof Error && err.message
            ? err.message
            : "Could not load catalogue right now."
        );
      });

    return () => controller.abort();
  }, [collection, genreId, parsedYear, sortBy, page, reloadNonce, syncUrl]);

  const hasActiveFilters = Boolean(
    collection || genreId || parsedYear || sortBy !== "popularity.desc"
  );

  const handleClearFilters = () => {
    setCollection(null);
    setGenreId(null);
    setYearInput("");
    setSortBy("popularity.desc");
    setPage(1);
  };

  const activeCollectionLabel = COLLECTIONS.find((c) => c.key === collection)?.label;
  const activeGenreLabel = genres.find((g) => g.id === genreId)?.name;

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div className="space-y-1.5">
          <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl">
            {activeCollectionLabel
              ? `${activeCollectionLabel} Movies`
              : activeGenreLabel
                ? `${activeGenreLabel} Movies`
                : "Discover Movies"}
          </h1>
          <p className="text-sm text-zinc-400">
            Browse collections or filter the catalogue by genre, release year, and sort order.
          </p>
        </div>

        {hasActiveFilters && (
          <Button
            variant="secondary"
            size="sm"
            onClick={handleClearFilters}
            className="self-start sm:self-auto"
          >
            <X className="h-3.5 w-3.5" aria-hidden="true" />
            Clear filters
          </Button>
        )}
      </div>

      <section
        aria-label="Catalogue filters"
        className="space-y-4 rounded-2xl border border-zinc-800 bg-zinc-900/60 p-4 sm:p-5"
      >
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Collections">
            <button
              type="button"
              onClick={() => {
                setCollection(null);
                setPage(1);
              }}
              aria-pressed={!collection}
              className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                !collection
                  ? "bg-red-600 text-white"
                  : "border border-zinc-700 bg-zinc-950 text-zinc-300 hover:text-white"
              }`}
            >
              All Movies
            </button>
            {COLLECTIONS.map((col) => {
              const active = collection === col.key;
              return (
                <button
                  key={col.key}
                  type="button"
                  onClick={() => {
                    setCollection(col.key);
                    setGenreId(null);
                    setYearInput("");
                    setSortBy("popularity.desc");
                    setPage(1);
                  }}
                  aria-pressed={active}
                  className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                    active
                      ? "bg-red-600 text-white"
                      : "border border-zinc-700 bg-zinc-950 text-zinc-300 hover:text-white"
                  }`}
                >
                  {col.label}
                </button>
              );
            })}
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2">
              <SlidersHorizontal className="h-4 w-4 text-zinc-400" aria-hidden="true" />
              <label htmlFor="discover-sort" className="sr-only">
                Sort movies by
              </label>
              <select
                id="discover-sort"
                value={sortBy}
                onChange={(e) => {
                  setCollection(null);
                  setSortBy(e.target.value as DiscoverSortBy);
                  setPage(1);
                }}
                aria-label="Sort movies by"
                className="h-9 rounded-lg border border-zinc-700 bg-zinc-950 px-3 text-xs font-medium text-white focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
              >
                {SORT_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <input
              type="number"
              min={1888}
              max={2100}
              value={yearInput}
              onChange={(e) => {
                setCollection(null);
                setYearInput(e.target.value);
                setPage(1);
              }}
              placeholder="Year"
              aria-label="Filter by release year"
              className="h-9 w-24 rounded-lg border border-zinc-700 bg-zinc-950 px-3 text-xs text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
          </div>
        </div>

        {genres.length > 0 && (
          <div className="flex flex-wrap items-center gap-2 border-t border-zinc-800/80 pt-3">
            <span className="mr-1 text-xs font-medium text-zinc-400">Genres:</span>
            <button
              type="button"
              onClick={() => {
                setCollection(null);
                setGenreId(null);
                setPage(1);
              }}
              aria-pressed={genreId === null && !collection}
              className={`rounded-full px-3 py-1 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                genreId === null && !collection
                  ? "bg-zinc-100 text-zinc-950"
                  : "border border-zinc-800 bg-zinc-950 text-zinc-300 hover:border-zinc-700 hover:text-white"
              }`}
            >
              All Genres
            </button>
            {genres.map((genre) => {
              const active = genreId === genre.id;
              return (
                <button
                  key={genre.id}
                  type="button"
                  onClick={() => {
                    setCollection(null);
                    setGenreId(active ? null : genre.id);
                    setPage(1);
                  }}
                  aria-pressed={active}
                  className={`rounded-full px-3 py-1 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                    active
                      ? "bg-red-600 text-white"
                      : "border border-zinc-800 bg-zinc-950 text-zinc-300 hover:border-zinc-700 hover:text-white"
                  }`}
                >
                  {genre.name}
                </button>
              );
            })}
          </div>
        )}
      </section>

      {loading && (
        <div
          aria-busy="true"
          aria-label="Loading movies"
          className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5"
        >
          {Array.from({ length: 10 }).map((_, index) => (
            <MovieCardSkeleton key={index} />
          ))}
        </div>
      )}

      {!loading && error && (
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-4 rounded-xl border border-red-900/50 bg-red-950/20 p-6 sm:flex-row sm:items-center"
        >
          <div className="flex items-start gap-3">
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-400" aria-hidden="true" />
            <div>
              <p className="text-sm font-semibold text-white">
                Could not load movies
              </p>
              <p className="mt-0.5 text-xs text-zinc-300">{error}</p>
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
      )}

      {!loading && !error && movies.length === 0 && (
        <div className="flex flex-col items-center justify-center rounded-2xl border border-zinc-800 bg-zinc-900/40 px-6 py-16 text-center">
          <Film className="h-10 w-10 text-zinc-600" aria-hidden="true" />
          <h2 className="mt-4 text-lg font-semibold text-white">
            No matching movies found
          </h2>
          <p className="mt-1 text-sm text-zinc-400">
            Try clearing your genre or year filters to see more titles.
          </p>
          {hasActiveFilters && (
            <Button variant="secondary" className="mt-5" onClick={handleClearFilters}>
              Clear filters
            </Button>
          )}
        </div>
      )}

      {!loading && !error && movies.length > 0 && (
        <div className="space-y-6">
          <p className="text-sm text-zinc-400">
            Showing <strong className="text-white">{movies.length}</strong> of{" "}
            <strong className="text-white">{totalItems}</strong> titles
          </p>

          <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5">
            {movies.map((movie) => (
              <MovieCard key={movie.tmdbMovieId} movie={movie} />
            ))}
          </div>

          <PaginationControls
            page={page}
            totalPages={totalPages}
            onPageChange={(nextPage) => setPage(nextPage)}
          />
        </div>
      )}
    </div>
  );
}
