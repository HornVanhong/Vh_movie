"use client";

import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import { Bookmark, BookmarkCheck, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { ApiClientError } from "@/lib/api-client";
import {
  addToWatchlist,
  fetchWatchlistStatus,
  removeFromWatchlist,
} from "@/lib/watchlist-api";
import { moviePagePath } from "@/lib/catalogue-api";
import type { MovieRef } from "@/types/catalogue";

interface WatchlistButtonProps {
  /** TMDB movie or VH Movie catalogue entry (SPEC-007 FR-040). */
  movie: MovieRef;
  movieTitle: string;
}

export function WatchlistButton({ movie, movieTitle }: WatchlistButtonProps) {
  const { source, id } = movie;
  const ref = useMemo(() => ({ source, id }) as MovieRef, [source, id]);
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const [inWatchlist, setInWatchlist] = useState(false);
  const [checking, setChecking] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (authLoading || !user) {
      setInWatchlist(false);
      setChecking(false);
      return;
    }

    const controller = new AbortController();
    setChecking(true);
    setError(null);

    fetchWatchlistStatus(ref, controller.signal)
      .then((res) => setInWatchlist(res.inWatchlist))
      .catch((err) => {
        if ((err as Error).name !== "AbortError") {
          setInWatchlist(false);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setChecking(false);
        }
      });

    return () => controller.abort();
  }, [authLoading, user, ref]);

  const handleToggle = async () => {
    if (!user) {
      router.push(`/login?next=${encodeURIComponent(moviePagePath(ref))}`);
      return;
    }

    setSaving(true);
    setError(null);

    try {
      if (inWatchlist) {
        await removeFromWatchlist(ref);
        setInWatchlist(false);
      } else {
        await addToWatchlist(ref);
        setInWatchlist(true);
      }
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 409) {
        setInWatchlist(true);
      } else if (err instanceof ApiClientError && err.status === 404 && inWatchlist) {
        setInWatchlist(false);
      } else if (err instanceof ApiClientError && err.status === 401) {
        router.push(`/login?next=${encodeURIComponent(moviePagePath(ref))}`);
      } else {
        setError(
          err instanceof Error ? err.message : "Could not update watchlist."
        );
      }
    } finally {
      setSaving(false);
    }
  };

  const disabled = authLoading || checking || saving;
  const label = saving
    ? inWatchlist
      ? "Removing..."
      : "Saving..."
    : inWatchlist
      ? "In Watchlist"
      : "Add to Watchlist";

  return (
    <div className="flex flex-col gap-1.5">
      <Button
        type="button"
        variant={inWatchlist ? "secondary" : "outline"}
        size="lg"
        disabled={disabled}
        aria-pressed={user ? inWatchlist : undefined}
        aria-label={
          inWatchlist
            ? `Remove ${movieTitle} from watchlist`
            : `Add ${movieTitle} to watchlist`
        }
        onClick={handleToggle}
      >
        {saving || checking ? (
          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
        ) : inWatchlist ? (
          <BookmarkCheck className="h-4 w-4 text-emerald-400" aria-hidden="true" />
        ) : (
          <Bookmark className="h-4 w-4" aria-hidden="true" />
        )}
        <span>{label}</span>
      </Button>

      {error && (
        <p role="alert" className="text-xs text-red-400">
          {error}
        </p>
      )}
    </div>
  );
}
