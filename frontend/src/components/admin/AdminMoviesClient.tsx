"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useCallback, useState, type FormEvent } from "react";
import { Plus, Search } from "lucide-react";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { Button } from "@/components/ui/button";
import { fetchAdminMovies } from "@/lib/admin-api";
import type { AdminMovieFilters, CatalogueMovieStatus } from "@/types/catalogue";
import { AdminDataState } from "./AdminDataState";
import { formatDateTime, inputClass, labelClass } from "./format";
import { MOVIE_DELETED_NOTICE, MOVIE_STATUS_LABELS, MovieStatusBadge } from "./movieStatus";
import { useAdminResource } from "./useAdminResource";

const linkButtonClass =
  "inline-flex h-10 items-center gap-2 rounded-lg bg-red-600 px-4 text-sm font-semibold text-white transition-colors hover:bg-red-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 focus-visible:ring-offset-2 focus-visible:ring-offset-zinc-950";

/** Admin list of VH Movie catalogue entries (FR-031). */
export function AdminMoviesClient() {
  const searchParams = useSearchParams();
  const deleted = searchParams.get("notice") === MOVIE_DELETED_NOTICE;
  const [q, setQ] = useState("");
  const [status, setStatus] = useState<"" | CatalogueMovieStatus>("");
  const [filters, setFilters] = useState<AdminMovieFilters>({});
  const [page, setPage] = useState(1);

  const load = useCallback((signal: AbortSignal) => fetchAdminMovies(filters, page, signal), [filters, page]);
  const { data, loading, error, retry } = useAdminResource(load);

  const handleSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(1);
    setFilters({ q: q.trim() || undefined, status: status || undefined });
  };

  const items = data?.items ?? [];

  return (
    <section aria-labelledby="admin-movies-heading" className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 id="admin-movies-heading" className="text-2xl font-bold text-white">
            Movies
          </h1>
          <p className="text-sm text-zinc-400">Titles added by VH Movie. Only published entries are public.</p>
        </div>
        <Link href="/admin/movies/new" className={linkButtonClass}>
          <Plus className="h-4 w-4" aria-hidden="true" />
          Add movie
        </Link>
      </div>

      {deleted && (
        <p role="status" className="rounded-xl border border-emerald-500/30 bg-emerald-950/30 p-3 text-sm text-emerald-200">
          The movie was deleted permanently.
        </p>
      )}

      <form onSubmit={handleSearch} role="search" aria-label="Search movies" className="grid grid-cols-1 gap-3 sm:grid-cols-[2fr_1fr_auto] sm:items-end">
        <div className="space-y-1">
          <label htmlFor="admin-movies-q" className={labelClass}>
            Title
          </label>
          <input id="admin-movies-q" type="search" maxLength={100} value={q} onChange={(e) => setQ(e.target.value)} className={inputClass} />
        </div>
        <div className="space-y-1">
          <label htmlFor="admin-movies-status" className={labelClass}>
            Status
          </label>
          <select id="admin-movies-status" value={status} onChange={(e) => setStatus(e.target.value as "" | CatalogueMovieStatus)} className={inputClass}>
            <option value="">All statuses</option>
            {Object.entries(MOVIE_STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </div>
        <Button type="submit">
          <Search className="h-4 w-4" aria-hidden="true" />
          Search
        </Button>
      </form>

      <AdminDataState loading={loading} error={error} isEmpty={items.length === 0} emptyMessage="No movies match these filters." onRetry={retry}>
        <div role="region" aria-labelledby="admin-movies-caption" tabIndex={0} className="relative overflow-x-auto rounded-xl border border-zinc-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500">
          <table className="w-full min-w-[640px] text-left text-sm">
            <caption id="admin-movies-caption" className="sr-only">
              Catalogue movies, most recently updated first
            </caption>
            <thead className="bg-zinc-900 text-xs uppercase tracking-wide text-zinc-400">
              <tr>
                <th scope="col" className="px-3 py-2">Title</th>
                <th scope="col" className="px-3 py-2">Status</th>
                <th scope="col" className="px-3 py-2">Release date</th>
                <th scope="col" className="px-3 py-2">Poster</th>
                <th scope="col" className="px-3 py-2">Updated</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800 text-zinc-200">
              {items.map((m) => (
                <tr key={m.id}>
                  <td className="max-w-xs px-3 py-2">
                    <Link
                      href={`/admin/movies/${encodeURIComponent(m.id)}`}
                      className="break-words rounded font-medium text-white underline-offset-2 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                    >
                      {m.title}
                    </Link>
                  </td>
                  <td className="px-3 py-2">
                    <MovieStatusBadge status={m.status} />
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-zinc-400">{m.releaseDate ?? "—"}</td>
                  <td className="px-3 py-2">{m.hasPoster ? "Yes" : <span className="text-amber-300">No</span>}</td>
                  <td className="whitespace-nowrap px-3 py-2 text-zinc-400">
                    <time dateTime={m.updatedAt}>{formatDateTime(m.updatedAt)}</time>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {data && <PaginationControls page={data.page} totalPages={data.totalPages} onPageChange={setPage} disabled={loading} />}
      </AdminDataState>
    </section>
  );
}
