"use client";

import { useCallback } from "react";
import { Skeleton } from "@/components/ui/skeleton";
import { fetchAdminSummary } from "@/lib/admin-api";
import type { AdminSummaryDto } from "@/types/admin";
import { AdminDataState } from "./AdminDataState";
import { formatDateTime } from "./format";
import { useAdminResource } from "./useAdminResource";

const TILES: Array<{ key: keyof Omit<AdminSummaryDto, "generatedAt">; label: string }> = [
  { key: "totalUsers", label: "Total users" },
  { key: "activeUsers", label: "Active users" },
  { key: "suspendedUsers", label: "Suspended users" },
  { key: "adminUsers", label: "Administrators" },
  { key: "totalReviews", label: "Total reviews" },
  { key: "visibleReviews", label: "Visible reviews" },
  { key: "hiddenReviews", label: "Hidden reviews" },
  { key: "watchlistItems", label: "Watchlist items" },
  { key: "usersWithWatchlistItems", label: "Users with a watchlist" },
  { key: "publishedMovies", label: "Published movies" },
  { key: "draftMovies", label: "Draft movies" },
  { key: "archivedMovies", label: "Archived movies" },
];

/** A count the server did not send (e.g. an older backend) shows "—" instead of breaking the page. */
function formatCount(value: unknown): string {
  return typeof value === "number" ? value.toLocaleString("en-US") : "—";
}

/** Admin overview counts (FR-018). */
export function AdminDashboardClient() {
  const load = useCallback((signal: AbortSignal) => fetchAdminSummary(signal), []);
  const { data, loading, error, retry } = useAdminResource(load);

  return (
    <section aria-labelledby="admin-overview-heading" className="space-y-5">
      <h1 id="admin-overview-heading" className="text-2xl font-bold text-white">
        Overview
      </h1>
      <AdminDataState
        loading={loading}
        error={error}
        isEmpty={!data}
        emptyMessage="No data."
        onRetry={retry}
        skeleton={
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {TILES.map((t) => (
              <Skeleton key={t.key} className="h-24" />
            ))}
          </div>
        }
      >
        {data && (
          <>
            <dl className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
              {TILES.map((tile) => (
                <div key={tile.key} className="rounded-xl border border-zinc-800 bg-zinc-900/60 p-4">
                  <dt className="text-sm text-zinc-400">{tile.label}</dt>
                  <dd className="mt-1 text-2xl font-bold text-white">{formatCount(data[tile.key])}</dd>
                </div>
              ))}
            </dl>
            <p className="mt-3 text-xs text-zinc-500">
              Counts as of <time dateTime={data.generatedAt}>{formatDateTime(data.generatedAt)}</time>
            </p>
          </>
        )}
      </AdminDataState>
    </section>
  );
}
