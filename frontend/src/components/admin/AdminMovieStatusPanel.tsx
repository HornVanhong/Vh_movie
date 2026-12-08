"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { AlertTriangle, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { deleteAdminMovie, updateAdminMovieStatus } from "@/lib/admin-api";
import { ApiClientError } from "@/lib/api-client";
import type { AdminMovieDto, CatalogueMovieStatus } from "@/types/catalogue";
import { CONFLICT_MESSAGE, MOVIE_DELETED_NOTICE } from "./movieStatus";
import { ReasonConfirmDialog } from "./ReasonConfirmDialog";
import { isAccessLost } from "./useAdminResource";

type ActionKey = "publish" | "archive" | "restore" | "delete";

interface ActionSpec {
  label: string;
  title: string;
  summary: (title: string) => string;
  confirmLabel: string;
  /** Target status; absent for delete. */
  to?: CatalogueMovieStatus;
  variant: "default" | "outline";
}

const ACTIONS: Record<ActionKey, ActionSpec> = {
  publish: {
    label: "Publish",
    title: "Publish movie",
    summary: (t) => `Publish "${t}"? It appears on the home page, in search and on its public page.`,
    confirmLabel: "Publish",
    to: "PUBLISHED",
    variant: "default",
  },
  archive: {
    label: "Archive",
    title: "Archive movie",
    summary: (t) =>
      `Archive "${t}"? It is removed from public pages, search and watchlists. Reviews and saved items are kept, and you can restore it later.`,
    confirmLabel: "Archive",
    to: "ARCHIVED",
    variant: "outline",
  },
  restore: {
    label: "Restore",
    title: "Restore movie",
    summary: (t) => `Restore "${t}"? It becomes public again.`,
    confirmLabel: "Restore",
    to: "PUBLISHED",
    variant: "default",
  },
  delete: {
    label: "Delete permanently",
    title: "Delete movie permanently",
    summary: (t) =>
      `Permanently delete the draft "${t}" and its artwork? This cannot be undone. Only the audit log keeps a record.`,
    confirmLabel: "Delete permanently",
    variant: "outline",
  },
};

/** Only the transitions valid from the current status (SPEC-007 §2.5). */
const AVAILABLE: Record<CatalogueMovieStatus, ActionKey[]> = {
  DRAFT: ["publish", "delete"],
  PUBLISHED: ["archive"],
  ARCHIVED: ["restore"],
};

interface StatusPanelProps {
  movie: AdminMovieDto;
  onChange: (movie: AdminMovieDto) => void;
  onReload: () => void;
}

/** Publish / archive / restore / delete, each confirmed with a reason (FR-035, FR-036). */
export function AdminMovieStatusPanel({ movie, onChange, onReload }: StatusPanelProps) {
  const router = useRouter();
  const { refreshUser } = useAuth();
  const [pending, setPending] = useState<ActionKey | null>(null);
  const [conflict, setConflict] = useState(false);
  const actions = AVAILABLE[movie.status] ?? [];
  const needsPoster = !movie.poster && (movie.status === "DRAFT" || movie.status === "ARCHIVED");

  const confirm = async (reason: string) => {
    if (!pending) return;
    const spec = ACTIONS[pending];
    try {
      if (pending === "delete") {
        await deleteAdminMovie(movie.id, reason);
        setPending(null);
        router.push(`/admin/movies?notice=${MOVIE_DELETED_NOTICE}`);
        return;
      }
      onChange(await updateAdminMovieStatus(movie.id, spec.to!, reason, movie.version));
      setPending(null);
    } catch (err) {
      if (isAccessLost(err)) void refreshUser();
      if (err instanceof ApiClientError && err.code === "MOVIE_VERSION_CONFLICT") {
        setPending(null);
        setConflict(true);
        return;
      }
      throw err; // the dialog stays open and shows the message
    }
  };

  return (
    <section aria-labelledby="admin-movie-status" className="space-y-4 rounded-2xl border border-zinc-800 bg-zinc-900/40 p-4 sm:p-6">
      <div className="space-y-1">
        <h2 id="admin-movie-status" className="text-lg font-semibold text-white">
          Status
        </h2>
        <p className="text-sm text-zinc-400">
          {movie.status === "DRAFT" && "Drafts are visible only to administrators. Deleting is possible until the first publish."}
          {movie.status === "PUBLISHED" && "This movie is public."}
          {movie.status === "ARCHIVED" && "This movie is hidden from the public. Restore it to make it public again."}
        </p>
        {needsPoster && <p className="text-sm text-amber-300">Upload a poster before publishing.</p>}
      </div>
      {conflict && (
        <div role="alert" className="flex flex-col items-start gap-3 rounded-xl border border-amber-500/40 bg-amber-950/30 p-4 text-sm text-amber-100 sm:flex-row sm:items-center sm:justify-between">
          <span className="flex items-center gap-2">
            <AlertTriangle className="h-4 w-4 shrink-0 text-amber-300" aria-hidden="true" />
            {CONFLICT_MESSAGE}
          </span>
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={() => {
              setConflict(false);
              onReload();
            }}
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Reload
          </Button>
        </div>
      )}
      <div className="flex flex-wrap gap-2">
        {actions.map((key) => (
          <Button
            key={key}
            type="button"
            variant={ACTIONS[key].variant}
            className={key === "delete" ? "border-red-500/50 text-red-200 hover:bg-red-950/40" : undefined}
            onClick={() => setPending(key)}
          >
            {ACTIONS[key].label}
          </Button>
        ))}
      </div>

      {pending && (
        <ReasonConfirmDialog
          title={ACTIONS[pending].title}
          summary={ACTIONS[pending].summary(movie.title)}
          confirmLabel={ACTIONS[pending].confirmLabel}
          onCancel={() => setPending(null)}
          onConfirm={confirm}
        />
      )}
    </section>
  );
}
