import { render } from "@testing-library/react";
import type { ReactElement } from "react";
import { vi } from "vitest";
import { AuthProvider } from "@/context/auth-context";

export const ADMIN_ME = { id: "admin-1", email: "admin@example.com", displayName: "Root Admin", role: "ADMIN" };
export const USER_ME = { id: "user-1", email: "user@example.com", displayName: "Plain User", role: "USER" };

export interface RecordedCall {
  path: string;
  params: URLSearchParams;
  method: string;
  body: unknown;
}

export type RouteHandler = (
  call: RecordedCall
) => Response | Promise<Response> | undefined | Promise<Response | undefined>;

export function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

export function apiError(status: number, code: string, message: string): Response {
  return json({ timestamp: "2026-12-08T10:00:00Z", status, code, message, path: "/api/v1/x" }, status);
}

export function paged<T>(items: T[], page = 1, totalPages = items.length ? 1 : 0) {
  return { items, page, size: 20, totalItems: items.length, totalPages };
}

/**
 * Replaces global fetch. `me` answers /users/me (null = signed out). Every call is recorded,
 * so tests can assert which admin endpoints were (or were not) requested.
 */
export function installFetch(me: object | null | Promise<never>, handler: RouteHandler = () => undefined) {
  const calls: RecordedCall[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: string | URL, init?: RequestInit) => {
      const url = new URL(String(input), "http://localhost");
      const call: RecordedCall = {
        path: url.pathname.replace("/api/v1", ""),
        params: url.searchParams,
        method: (init?.method ?? "GET").toUpperCase(),
        body:
          init?.body instanceof FormData
            ? init.body
            : init?.body
              ? JSON.parse(String(init.body))
              : undefined,
      };
      calls.push(call);
      if (call.path === "/users/me") {
        if (me instanceof Promise) return me;
        return me ? json(me) : new Response(null, { status: 401 });
      }
      if (call.path === "/auth/refresh") return new Response(null, { status: 401 });
      if (call.path === "/auth/csrf") return new Response(null, { status: 204 });
      return (await handler(call)) ?? new Response(null, { status: 404 });
    })
  );
  return calls;
}

export const adminCalls = (calls: RecordedCall[]) => calls.filter((c) => c.path.startsWith("/admin"));

export function renderWithAuth(ui: ReactElement) {
  return render(<AuthProvider>{ui}</AuthProvider>);
}

export function setCsrfCookie() {
  Object.defineProperty(document, "cookie", { writable: true, value: "XSRF-TOKEN=vitest-csrf" });
}

export const MOVIE_ID = "11111111-2222-4333-8444-555555555555";

/** An `AdminMovieDto` (SPEC-007) with overridable fields. */
export function adminMovie(overrides: Record<string, unknown> = {}) {
  return {
    id: MOVIE_ID,
    title: "The Quiet Harbour",
    overview: "A lighthouse keeper's last winter.",
    releaseDate: "2026-03-14",
    runtimeMinutes: 104,
    genres: ["DRAMA", "MYSTERY"],
    trailerYoutubeKey: "dQw4w9WgXcQ",
    status: "DRAFT",
    version: 3,
    firstPublishedAt: null,
    publishedAt: null,
    poster: null,
    backdrop: null,
    createdAt: "2026-12-01T09:00:00Z",
    updatedAt: "2026-12-02T09:00:00Z",
    ...overrides,
  };
}

export const POSTER = {
  url: "/api/v1/catalogue/images/99999999-2222-4333-8444-555555555555",
  contentType: "image/jpeg",
  width: 600,
  height: 900,
  byteSize: 120_000,
  credit: "Studio North",
};
