"use client";

import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { AlertCircle, Film, RefreshCw, Search, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { MovieCard, MovieCardSkeleton } from "@/components/movies/MovieCard";
import { FromVhMovieSection } from "@/components/movies/FromVhMovieSection";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { searchMovies } from "@/lib/movies-api";
import type { MovieSummaryDto } from "@/types/movie";

const DEBOUNCE_MS = 350;

function parsePositiveInt(raw: string | null): number | null {
  if (!raw || !/^\d+$/.test(raw.trim())) return null;
  const val = Number(raw.trim());
  return Number.isSafeInteger(val) && val > 0 ? val : null;
}

export function SearchClient() {
  const router = useRouter();
  const searchParams = useSearchParams();

  const initialQuery = searchParams.get("query") ?? "";
  const initialYear = searchParams.get("year") ?? "";
  const initialPage = parsePositiveInt(searchParams.get("page")) ?? 1;

  const [inputQuery, setInputQuery] = useState(initialQuery);
  const [debouncedQuery, setDebouncedQuery] = useState(initialQuery.trim());
  const [yearInput, setYearInput] = useState(initialYear);
  const [page, setPage] = useState(initialPage);

  const [movies, setMovies] = useState<MovieSummaryDto[]>([]);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  const abortRef = useRef<AbortController | null>(null);
  const routerRef = useRef(router);
  routerRef.current = router;
  const lastSyncedQsRef = useRef<string | null>(null);

  // Sync only when navigating externally (e.g. Navbar quick-search), not our own replace()
  useEffect(() => {
    const currentQs = searchParams.toString();
    if (lastSyncedQsRef.current === currentQs) {
      return;
    }
    lastSyncedQsRef.current = currentQs;
    const paramQ = searchParams.get("query") ?? "";
    const paramY = searchParams.get("year") ?? "";
    const paramP = parsePositiveInt(searchParams.get("page")) ?? 1;
    setInputQuery(paramQ);
    setDebouncedQuery(paramQ.trim());
    setYearInput(paramY);
    setPage(paramP);
  }, [searchParams]);

  // Debounce typed query changes and reset to page 1
  useEffect(() => {
    const trimmed = inputQuery.trim();
    if (trimmed === debouncedQuery) return;
    const timer = setTimeout(() => {
      setPage(1);
      setDebouncedQuery(trimmed);
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [inputQuery, debouncedQuery]);

  const parsedYear = (() => {
    const num = parsePositiveInt(yearInput);
    return num && num >= 1888 && num <= 2100 ? num : null;
  })();

  const syncUrl = useCallback((q: string, y: number | null, p: number) => {
    const sp = new URLSearchParams();
    if (q) sp.set("query", q);
    if (y) sp.set("year", String(y));
    if (q && p > 1) sp.set("page", String(p));
    const qs = sp.toString();
    if (lastSyncedQsRef.current === qs) return;
    lastSyncedQsRef.current = qs;
    routerRef.current.replace(qs ? `/search?${qs}` : "/search", { scroll: false });
  }, []);

  useEffect(() => {
    abortRef.current?.abort();

    if (!debouncedQuery) {
      setMovies([]);
      setTotalItems(0);
      setTotalPages(0);
      setLoading(false);
      setError(null);
      return;
    }

    syncUrl(debouncedQuery, parsedYear, page);

    const controller = new AbortController();
    abortRef.current = controller;
    setLoading(true);
    setError(null);

    searchMovies(
      { query: debouncedQuery, year: parsedYear, page },
      controller.signal
    )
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
            : "Could not complete search right now."
        );
      });

    return () => controller.abort();
  }, [debouncedQuery, parsedYear, page, reloadNonce, syncUrl]);

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = inputQuery.trim();
    setPage(1);
    setDebouncedQuery(trimmed);
  };

  const handleClear = () => {
    lastSyncedQsRef.current = "";
    setInputQuery("");
    setDebouncedQuery("");
    setYearInput("");
    setPage(1);
    setMovies([]);
    setError(null);
    routerRef.current.replace("/search", { scroll: false });
  };

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-10 sm:px-6 lg:px-8">
      <div className="space-y-2">
        <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl">
          Search Movies
        </h1>
        <p className="text-sm text-zinc-400">
          Find films by title and optionally narrow results by release year.
        </p>
      </div>

      <form
        onSubmit={handleSubmit}
        role="search"
        className="flex flex-col gap-3 rounded-2xl border border-zinc-800 bg-zinc-900/60 p-4 sm:flex-row sm:items-center"
      >
        <div className="relative flex-1">
          <Search
            className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-zinc-400"
            aria-hidden="true"
          />
          <input
            type="text"
            inputMode="search"
            value={inputQuery}
            onChange={(e) => setInputQuery(e.target.value)}
            maxLength={100}
            placeholder="Search movie title (e.g. Dune, Inception, Spirited Away)..."
            aria-label="Movie title search"
            className="h-11 w-full rounded-lg border border-zinc-700/80 bg-zinc-950 pl-10 pr-10 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
          />
          {(inputQuery || yearInput) && (
            <button
              type="button"
              onClick={handleClear}
              aria-label="Clear search"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-1 text-zinc-400 hover:bg-zinc-800 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
            >
              <X className="h-4 w-4" aria-hidden="true" />
            </button>
          )}
        </div>

        <div className="flex items-center gap-3">
          <input
            type="number"
            min={1888}
            max={2100}
            value={yearInput}
            onChange={(e) => {
              setPage(1);
              setYearInput(e.target.value);
            }}
            placeholder="Year"
            aria-label="Filter by release year"
            className="h-11 w-28 rounded-lg border border-zinc-700/80 bg-zinc-950 px-3 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
          />
          <Button type="submit" className="h-11 px-6">
            Search
          </Button>
        </div>
      </form>

      {/* Catalogue matches sit above TMDB results; their errors are separate (FR-039). */}
      {debouncedQuery && <FromVhMovieSection variant="block" query={debouncedQuery} year={parsedYear} limit={10} />}

      {!debouncedQuery && !loading && (
        <div className="flex flex-col items-center justify-center rounded-2xl border border-zinc-800/80 bg-zinc-900/40 px-6 py-16 text-center">
          <Search className="h-10 w-10 text-zinc-600" aria-hidden="true" />
          <h2 className="mt-4 text-lg font-semibold text-white">
            Start typing to search
          </h2>
          <p className="mt-1 max-w-md text-sm text-zinc-400">
            Enter a movie title above to explore matching titles, posters, release years,
            and ratings.
          </p>
        </div>
      )}

      {loading && (
        <div
          aria-busy="true"
          aria-label="Searching movies"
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
              <p className="text-sm font-semibold text-white">Search failed</p>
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

      {!loading && !error && debouncedQuery && movies.length === 0 && (
        <div className="flex flex-col items-center justify-center rounded-2xl border border-zinc-800 bg-zinc-900/40 px-6 py-16 text-center">
          <Film className="h-10 w-10 text-zinc-600" aria-hidden="true" />
          <h2 className="mt-4 text-lg font-semibold text-white">
            No movies found for &ldquo;{debouncedQuery}&rdquo;
          </h2>
          <p className="mt-1 text-sm text-zinc-400">
            Check your spelling, remove the year filter, or try another title.
          </p>
          <Button variant="secondary" className="mt-5" onClick={handleClear}>
            Clear search
          </Button>
        </div>
      )}

      {!loading && !error && movies.length > 0 && (
        <div className="space-y-6">
          <p className="text-sm text-zinc-400">
            Showing <strong className="text-white">{movies.length}</strong> of{" "}
            <strong className="text-white">{totalItems}</strong> results for{" "}
            <span className="text-zinc-200">&ldquo;{debouncedQuery}&rdquo;</span>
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
