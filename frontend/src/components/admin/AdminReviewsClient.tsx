"use client";

import Link from "next/link";
import { useCallback, useState, type FormEvent } from "react";
import { Star } from "lucide-react";
import { FieldError, fieldErrorProps } from "@/components/auth/FieldError";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { fetchAdminReviews, updateReviewVisibility } from "@/lib/admin-api";
import type { AdminReviewDto, AdminReviewFilters, ReviewVisibility } from "@/types/admin";
import { catalogueMoviePath } from "@/lib/catalogue-api";
import { AdminDataState } from "./AdminDataState";
import { UUID_PATTERN, formatDateTime, inputClass, labelClass } from "./format";
import { ReasonConfirmDialog } from "./ReasonConfirmDialog";
import { isAccessLost, useAdminResource } from "./useAdminResource";

const CLAMP_LENGTH = 240;

/** Link target, label and accessible description of the movie a review belongs to. */
function movieOf(r: AdminReviewDto) {
  if (r.movieSource === "CATALOGUE" && r.catalogueMovieId) {
    return {
      href: catalogueMoviePath(r.catalogueMovieId),
      label: r.catalogueMovieTitle ?? "VH Movie entry",
      describe: `VH Movie entry ${r.catalogueMovieTitle ?? r.catalogueMovieId}`,
    };
  }
  return { href: `/movies/${r.tmdbMovieId}`, label: `Movie ${r.tmdbMovieId}`, describe: `movie ${r.tmdbMovieId}` };
}

function ReviewContent({ content }: { content: string | null }) {
  const [expanded, setExpanded] = useState(false);
  if (!content) return <p className="text-sm italic text-zinc-500">No text, rating only.</p>;
  const long = content.length > CLAMP_LENGTH;
  const shown = long && !expanded ? `${content.slice(0, CLAMP_LENGTH)}…` : content;
  return (
    <div className="space-y-1">
      {/* Rendered as text, never as HTML: review content is untrusted. */}
      <p className="whitespace-pre-wrap break-words text-sm text-zinc-200">{shown}</p>
      {long && (
        <button
          type="button"
          aria-expanded={expanded}
          onClick={() => setExpanded((v) => !v)}
          className="rounded text-xs font-medium text-red-300 hover:text-red-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
        >
          {expanded ? "Show less" : "Show more"}
        </button>
      )}
    </div>
  );
}

/** Admin review moderation list with hide / restore (FR-022–FR-024). */
export function AdminReviewsClient() {
  const { refreshUser } = useAuth();
  const [visibility, setVisibility] = useState<"ALL" | ReviewVisibility>("ALL");
  const [movieId, setMovieId] = useState("");
  const [movieIdError, setMovieIdError] = useState<string | undefined>();
  const [catalogueId, setCatalogueId] = useState("");
  const [catalogueIdError, setCatalogueIdError] = useState<string | undefined>();
  const [filters, setFilters] = useState<AdminReviewFilters>({ visibility: "ALL" });
  const [page, setPage] = useState(1);
  const [target, setTarget] = useState<AdminReviewDto | null>(null);

  const load = useCallback((signal: AbortSignal) => fetchAdminReviews(filters, page, signal), [filters, page]);
  const { data, setData, loading, error, retry } = useAdminResource(load);

  const handleFilter = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = movieId.trim();
    const catalogue = catalogueId.trim();
    const movieError =
      trimmed && !/^[1-9]\d{0,9}$/.test(trimmed) ? "Enter a positive whole number." : undefined;
    const catalogueError =
      catalogue && !UUID_PATTERN.test(catalogue)
        ? "Enter a full ID (UUID)."
        : catalogue && trimmed
          ? "Filter by a TMDB movie or a VH Movie entry, not both."
          : undefined;
    setMovieIdError(movieError);
    setCatalogueIdError(catalogueError);
    if (movieError || catalogueError) {
      document.getElementById(movieError ? "admin-reviews-movie" : "admin-reviews-catalogue")?.focus();
      return;
    }
    setPage(1);
    setFilters({
      visibility,
      tmdbMovieId: trimmed ? Number(trimmed) : undefined,
      catalogueMovieId: catalogue || undefined,
    });
  };

  const confirmVisibility = async (reason: string) => {
    if (!target) return;
    const next: ReviewVisibility = target.visibility === "VISIBLE" ? "HIDDEN" : "VISIBLE";
    try {
      const updated = await updateReviewVisibility(target.id, next, reason);
      setData((prev) =>
        prev ? { ...prev, items: prev.items.map((r) => (r.id === updated.id ? updated : r)) } : prev
      );
      setTarget(null);
    } catch (err) {
      if (isAccessLost(err)) void refreshUser();
      throw err;
    }
  };

  const items = data?.items ?? [];

  return (
    <section aria-labelledby="admin-reviews-heading" className="space-y-5">
      <h1 id="admin-reviews-heading" className="text-2xl font-bold text-white">
        Reviews
      </h1>

      <form onSubmit={handleFilter} aria-label="Filter reviews" className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_1fr_1.5fr_auto] lg:items-start">
        <div className="space-y-1">
          <label htmlFor="admin-reviews-visibility" className={labelClass}>
            Visibility
          </label>
          <select
            id="admin-reviews-visibility"
            value={visibility}
            onChange={(e) => setVisibility(e.target.value as "ALL" | ReviewVisibility)}
            className={inputClass}
          >
            <option value="ALL">All</option>
            <option value="VISIBLE">Visible</option>
            <option value="HIDDEN">Hidden</option>
          </select>
        </div>
        <div className="space-y-1">
          <label htmlFor="admin-reviews-movie" className={labelClass}>
            TMDB movie ID (optional)
          </label>
          <input
            id="admin-reviews-movie"
            inputMode="numeric"
            value={movieId}
            onChange={(e) => setMovieId(e.target.value)}
            className={inputClass}
            {...fieldErrorProps("admin-reviews-movie", movieIdError)}
          />
          <FieldError inputId="admin-reviews-movie" message={movieIdError} />
        </div>
        <div className="space-y-1">
          <label htmlFor="admin-reviews-catalogue" className={labelClass}>
            VH Movie entry ID (optional)
          </label>
          <input
            id="admin-reviews-catalogue"
            value={catalogueId}
            onChange={(e) => setCatalogueId(e.target.value)}
            className={inputClass}
            {...fieldErrorProps("admin-reviews-catalogue", catalogueIdError)}
          />
          <FieldError inputId="admin-reviews-catalogue" message={catalogueIdError} />
        </div>
        <Button type="submit" className="sm:col-span-2 lg:col-span-1 lg:mt-5">Apply filters</Button>
      </form>

      <AdminDataState loading={loading} error={error} isEmpty={items.length === 0} emptyMessage="No reviews match these filters." onRetry={retry}>
        <ul className="space-y-3" aria-label="Reviews, most recently updated first">
          {items.map((r) => {
            const hidden = r.visibility === "HIDDEN";
            const movie = movieOf(r);
            return (
              <li key={r.id}>
                <article
                  aria-label={`Review by ${r.authorDisplayName} for ${movie.describe}`}
                  className="space-y-3 rounded-xl border border-zinc-800 bg-zinc-900/60 p-4"
                >
                  <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
                    <span className="font-semibold text-white">{r.authorDisplayName}</span>
                    <Link
                      href={movie.href}
                      className="rounded text-red-300 underline-offset-2 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                    >
                      {movie.label}
                    </Link>
                    {r.catalogueMovieStatus === "ARCHIVED" && (
                      <span className="rounded-full border border-zinc-600 bg-zinc-800 px-2 py-0.5 text-xs font-semibold text-zinc-200">
                        Archived
                      </span>
                    )}
                    <span className="inline-flex items-center gap-1 text-zinc-300">
                      <Star className="h-3.5 w-3.5 fill-amber-400 text-amber-400" aria-hidden="true" />
                      {r.rating} / 5
                    </span>
                    <span
                      className={
                        hidden
                          ? "rounded-full border border-amber-500/40 bg-amber-500/10 px-2 py-0.5 text-xs font-semibold text-amber-200"
                          : "rounded-full border border-emerald-500/40 bg-emerald-500/10 px-2 py-0.5 text-xs font-semibold text-emerald-200"
                      }
                    >
                      {hidden ? "Hidden" : "Visible"}
                    </span>
                  </div>
                  <ReviewContent content={r.content} />
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-zinc-500">
                    <span>
                      Updated {formatDateTime(r.updatedAt)}
                      {hidden && r.hiddenAt ? ` · Hidden ${formatDateTime(r.hiddenAt)}` : ""}
                    </span>
                    <Button
                      type="button"
                      size="sm"
                      variant={hidden ? "secondary" : "outline"}
                      aria-label={`${hidden ? "Restore" : "Hide"} review by ${r.authorDisplayName} for ${movie.describe}`}
                      onClick={() => setTarget(r)}
                    >
                      {hidden ? "Restore" : "Hide"}
                    </Button>
                  </div>
                </article>
              </li>
            );
          })}
        </ul>
        {data && <PaginationControls page={data.page} totalPages={data.totalPages} onPageChange={setPage} disabled={loading} />}
      </AdminDataState>

      {target && (
        <ReasonConfirmDialog
          title={target.visibility === "VISIBLE" ? "Hide review" : "Restore review"}
          summary={
            target.visibility === "VISIBLE"
              ? `Hide the review by ${target.authorDisplayName}? It disappears from public lists and averages; only the author still sees it.`
              : `Restore the review by ${target.authorDisplayName}? It becomes public again.`
          }
          confirmLabel={target.visibility === "VISIBLE" ? "Hide review" : "Restore review"}
          onCancel={() => setTarget(null)}
          onConfirm={confirmVisibility}
        />
      )}
    </section>
  );
}
