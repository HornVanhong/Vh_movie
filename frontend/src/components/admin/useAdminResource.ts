"use client";

import { useCallback, useEffect, useState, type Dispatch, type SetStateAction } from "react";
import { useAuth } from "@/context/auth-context";
import { ApiClientError } from "@/lib/api-client";

/** True for the responses that mean "your session or role changed" (SPEC-006 §2.11). */
export function isAccessLost(err: unknown): boolean {
  return err instanceof ApiClientError && (err.status === 401 || err.status === 403);
}

export interface AdminResource<T> {
  data: T | null;
  setData: Dispatch<SetStateAction<T | null>>;
  loading: boolean;
  error: string | null;
  retry: () => void;
}

/**
 * Loads one admin view's data with loading / error / retry state. `load` must be memoised
 * (useCallback); it reruns when it changes. A 401/403 re-checks the session so `AdminGuard`
 * can show the sign-in or access-denied screen.
 */
export function useAdminResource<T>(load: (signal: AbortSignal) => Promise<T>): AdminResource<T> {
  const { refreshUser } = useAuth();
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    load(controller.signal)
      .then((result) => {
        if (!controller.signal.aborted) setData(result);
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted || (err as Error)?.name === "AbortError") return;
        if (isAccessLost(err)) void refreshUser();
        setError(err instanceof Error && err.message ? err.message : "Something went wrong.");
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [load, nonce, refreshUser]);

  const retry = useCallback(() => setNonce((n) => n + 1), []);
  return { data, setData, loading, error, retry };
}
