"use client";

import type { ReactNode } from "react";
import { AlertCircle, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";

interface AdminDataStateProps {
  loading: boolean;
  error: string | null;
  isEmpty: boolean;
  emptyMessage: string;
  onRetry: () => void;
  /** Shown while loading for the first time. */
  skeleton?: ReactNode;
  children: ReactNode;
}

/** Shared loading / error-with-Retry / empty states for every admin view (SPEC-006 §2.11). */
export function AdminDataState({
  loading,
  error,
  isEmpty,
  emptyMessage,
  onRetry,
  skeleton,
  children,
}: AdminDataStateProps) {
  if (error) {
    return (
      <div
        role="alert"
        className="flex flex-col items-start gap-3 rounded-xl border border-red-500/30 bg-red-950/30 p-4 text-sm text-red-200 sm:flex-row sm:items-center sm:justify-between"
      >
        <div className="flex items-center gap-2">
          <AlertCircle className="h-4 w-4 shrink-0 text-red-400" aria-hidden="true" />
          <span>{error}</span>
        </div>
        <Button type="button" variant="secondary" size="sm" onClick={onRetry}>
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          Retry
        </Button>
      </div>
    );
  }
  if (loading && isEmpty) {
    return (
      <div aria-busy="true" aria-label="Loading" className="space-y-3">
        {skeleton ?? (
          <>
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
          </>
        )}
      </div>
    );
  }
  if (isEmpty) {
    return (
      <p className="rounded-xl border border-zinc-800 bg-zinc-900/50 p-6 text-sm text-zinc-400">
        {emptyMessage}
      </p>
    );
  }
  return <div aria-busy={loading}>{children}</div>;
}
