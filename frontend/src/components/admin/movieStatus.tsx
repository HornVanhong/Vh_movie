import type { CatalogueMovieStatus } from "@/types/catalogue";
import { cn } from "@/lib/utils";

export const CONFLICT_MESSAGE = "Someone else changed this movie. Reload to see the latest version.";

/** `?notice=` value the list shows after a permanent delete. */
export const MOVIE_DELETED_NOTICE = "deleted";

export const MOVIE_STATUS_LABELS: Record<CatalogueMovieStatus, string> = {
  DRAFT: "Draft",
  PUBLISHED: "Published",
  ARCHIVED: "Archived",
};

const STATUS_STYLES: Record<CatalogueMovieStatus, string> = {
  DRAFT: "border-sky-500/40 bg-sky-500/10 text-sky-200",
  PUBLISHED: "border-emerald-500/40 bg-emerald-500/10 text-emerald-200",
  ARCHIVED: "border-zinc-600 bg-zinc-800 text-zinc-200",
};

/** Text badge for a catalogue entry's status; the colour is never the only signal. */
export function MovieStatusBadge({ status }: { status: CatalogueMovieStatus }) {
  return (
    <span className={cn("inline-flex rounded-full border px-2 py-0.5 text-xs font-semibold", STATUS_STYLES[status])}>
      {MOVIE_STATUS_LABELS[status] ?? status}
    </span>
  );
}
