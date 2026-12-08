import { expect, type Locator, type Page } from "@playwright/test";

/** Stateful `/api/v1` mock for the admin portal E2E tests (SPEC-006). */

export type Role = "ADMIN" | "USER";
const PROFILES: Record<Role, object> = {
  ADMIN: { id: "admin-1", email: "admin@example.com", displayName: "RootAdmin", role: "ADMIN" },
  USER: { id: "user-9", email: "user@example.com", displayName: "PlainUser", role: "USER" },
};

const paged = <T,>(items: T[]) => ({ items, page: 1, size: 20, totalItems: items.length, totalPages: items.length ? 1 : 0 });
const movie = (id: number, title: string) => ({
  tmdbMovieId: id, title, overview: "Synthetic overview.", posterPath: null, backdropPath: null,
  releaseDate: "1999-10-15", voteAverage: 8.1, genreIds: [18],
});

/** A catalogue entry as the mock stores it (SPEC-007 `AdminMovieDto` fields). */
export interface MockMovie {
  id: string;
  title: string;
  overview: string | null;
  releaseDate: string | null;
  runtimeMinutes: number | null;
  genres: string[];
  trailerYoutubeKey: string | null;
  status: "DRAFT" | "PUBLISHED" | "ARCHIVED";
  version: number;
  firstPublishedAt: string | null;
  publishedAt: string | null;
  poster: { url: string; contentType: string; width: number; height: number; byteSize: number; credit: string | null } | null;
  backdrop: MockMovie["poster"];
  createdAt: string;
  updatedAt: string;
}

export interface MockState {
  role: Role | null;
  adminRequests: string[];
  movies: MockMovie[];
  /** Catalogue entry IDs on the signed-in user's watchlist. */
  watchlist: string[];
  catalogueReviews: Array<{ id: string; catalogueMovieId: string; rating: number; content: string | null }>;
}

let uuidCounter = 0;
/** Deterministic UUIDs; the frontend rejects non-UUID catalogue IDs. */
export const mockUuid = () => `00000000-0000-4000-8000-${String(++uuidCounter).padStart(12, "0")}`;

/** A published entry with a poster, for seeding public-page tests. */
export function publishedMovie(title: string, overrides: Partial<MockMovie> = {}): MockMovie {
  const at = "2026-12-01T09:00:00Z";
  return {
    id: mockUuid(), title, overview: "Made by VH Movie.", releaseDate: "2026-03-14", runtimeMinutes: 95,
    genres: ["DRAMA"], trailerYoutubeKey: "dQw4w9WgXcQ", status: "PUBLISHED", version: 2,
    firstPublishedAt: at, publishedAt: at,
    poster: { url: `/api/v1/catalogue/images/${mockUuid()}`, contentType: "image/jpeg", width: 600, height: 900, byteSize: 1000, credit: "Studio North" },
    backdrop: null, createdAt: at, updatedAt: at, ...overrides,
  };
}

/** 1×1 transparent PNG served for every catalogue image URL. */
const PIXEL_PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=", "base64"
);
const TRAILER_KEY = /(?:youtu\.be\/|[?&]v=)([A-Za-z0-9_-]{11})/;

export async function mockAdminApi(page: Page, initialRole: Role | null): Promise<MockState> {
  const state: MockState = { role: initialRole, adminRequests: [], movies: [], watchlist: [], catalogueReviews: [] };
  const users = [
    { id: "admin-1", email: "admin@example.com", displayName: "RootAdmin", role: "ADMIN", status: "ACTIVE", createdAt: "2026-12-01T09:00:00Z" },
    { id: "u-ann", email: "ann@example.com", displayName: "Ann", role: "USER", status: "ACTIVE", createdAt: "2026-12-02T09:00:00Z" },
    { id: "u-bob", email: "bob@example.com", displayName: "Bob", role: "USER", status: "ACTIVE", createdAt: "2026-12-03T09:00:00Z" },
  ];
  const reviews = [
    { id: "r-1", tmdbMovieId: 550, authorId: "u-bob", authorDisplayName: "Bob", rating: 1, content: "Rude words about the cast.",
      visibility: "VISIBLE", hiddenAt: null, createdAt: "2026-12-04T12:00:00Z", updatedAt: "2026-12-04T12:00:00Z" },
    { id: "r-2", tmdbMovieId: 13, authorId: "u-ann", authorDisplayName: "Ann", rating: 5, content: "A gentle classic.",
      visibility: "VISIBLE", hiddenAt: null, createdAt: "2026-12-05T12:00:00Z", updatedAt: "2026-12-05T12:00:00Z" },
  ];
  const audit: object[] = [
    { id: "a-0", actorId: null, action: "ADMIN_BOOTSTRAPPED", targetType: "USER", targetId: "admin-1", reason: null,
      beforeState: "USER", afterState: "ADMIN", createdAt: "2026-12-01T09:00:00Z" },
  ];
  const now = () => new Date().toISOString();

  await page.route("**/api/v1/**", async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname.replace("/api/v1", "");
    const method = route.request().method();
    const json = (body: unknown, status = 200) =>
      route.fulfill({ status, contentType: "application/json", body: JSON.stringify(body) });
    const body = () => JSON.parse(route.request().postData() ?? "{}");

    if (path.startsWith("/admin")) state.adminRequests.push(`${method} ${path}`);

    if (path === "/auth/csrf") {
      return route.fulfill({ status: 204, headers: { "Set-Cookie": "XSRF-TOKEN=e2e; Path=/; SameSite=Lax" } });
    }
    if (path === "/auth/login") {
      state.role = "ADMIN";
      return json(PROFILES.ADMIN);
    }
    if (path === "/auth/logout") {
      state.role = null;
      return route.fulfill({ status: 204 });
    }
    if (path === "/auth/refresh") return state.role ? json(PROFILES[state.role]) : route.fulfill({ status: 401 });
    if (path === "/users/me") return state.role ? json(PROFILES[state.role]) : route.fulfill({ status: 401 });

    if (path.startsWith("/admin")) {
      if (state.role !== "ADMIN") return json({ status: 403, code: "FORBIDDEN", message: "Access denied" }, 403);
      if (path === "/admin/dashboard/summary") {
        return json({
          totalUsers: users.length, activeUsers: users.filter((u) => u.status === "ACTIVE").length,
          suspendedUsers: users.filter((u) => u.status === "SUSPENDED").length, adminUsers: 1,
          totalReviews: reviews.length, visibleReviews: reviews.filter((r) => r.visibility === "VISIBLE").length,
          hiddenReviews: reviews.filter((r) => r.visibility === "HIDDEN").length,
          watchlistItems: 7, usersWithWatchlistItems: 2,
          publishedMovies: state.movies.filter((m) => m.status === "PUBLISHED").length,
          draftMovies: state.movies.filter((m) => m.status === "DRAFT").length,
          archivedMovies: state.movies.filter((m) => m.status === "ARCHIVED").length,
          generatedAt: now(),
        });
      }
      if (path === "/admin/users") {
        const q = (url.searchParams.get("q") ?? "").toLowerCase();
        return json(paged(users.filter((u) => !q || u.email.includes(q) || u.displayName.toLowerCase().includes(q)).slice().reverse()));
      }
      const userMatch = path.match(/^\/admin\/users\/([^/]+)\/status$/);
      if (userMatch && method === "PATCH") {
        const target = users.find((u) => u.id === userMatch[1])!;
        const { status, reason } = body();
        audit.unshift({ id: `a-${audit.length}`, actorId: "admin-1", action: status === "SUSPENDED" ? "USER_SUSPENDED" : "USER_REACTIVATED",
          targetType: "USER", targetId: target.id, reason, beforeState: target.status, afterState: status, createdAt: now() });
        target.status = status;
        return json(target);
      }
      if (path === "/admin/reviews") {
        const visibility = url.searchParams.get("visibility") ?? "ALL";
        return json(paged(reviews.filter((r) => visibility === "ALL" || r.visibility === visibility)));
      }
      const reviewMatch = path.match(/^\/admin\/reviews\/([^/]+)\/visibility$/);
      if (reviewMatch && method === "PATCH") {
        const target = reviews.find((r) => r.id === reviewMatch[1])!;
        const { visibility, reason } = body();
        audit.unshift({ id: `a-${audit.length}`, actorId: "admin-1", action: visibility === "HIDDEN" ? "REVIEW_HIDDEN" : "REVIEW_RESTORED",
          targetType: "REVIEW", targetId: target.id, reason, beforeState: target.visibility, afterState: visibility, createdAt: now() });
        target.visibility = visibility;
        target.hiddenAt = (visibility === "HIDDEN" ? now() : null) as never;
        return json(target);
      }
      if (path === "/admin/audit-log") return json(paged(audit));

      // ---- SPEC-007 catalogue ----
      const recordMovie = (action: string, m: MockMovie, extra: object = {}) =>
        audit.unshift({ id: `a-${audit.length}`, actorId: "admin-1", action, targetType: "MOVIE", targetId: m.id,
          reason: null, beforeState: null, afterState: null, changedFields: [], createdAt: now(), ...extra });
      if (path === "/admin/movies" && method === "GET") {
        const q = (url.searchParams.get("q") ?? "").toLowerCase();
        const status = url.searchParams.get("status");
        return json(paged(state.movies
          .filter((m) => (!q || m.title.toLowerCase().includes(q)) && (!status || m.status === status))
          .map((m) => ({ id: m.id, title: m.title, status: m.status, releaseDate: m.releaseDate, hasPoster: !!m.poster, updatedAt: m.updatedAt }))));
      }
      const fields = (b: Record<string, unknown>) => ({
        title: String(b.title), overview: (b.overview as string) ?? null, releaseDate: (b.releaseDate as string) ?? null,
        runtimeMinutes: (b.runtimeMinutes as number) ?? null, genres: (b.genres as string[]) ?? [],
        trailerYoutubeKey: b.trailerUrl ? (TRAILER_KEY.exec(String(b.trailerUrl))?.[1] ?? null) : null,
      });
      if (path === "/admin/movies" && method === "POST") {
        const m: MockMovie = { id: mockUuid(), ...fields(body()), status: "DRAFT", version: 0, firstPublishedAt: null,
          publishedAt: null, poster: null, backdrop: null, createdAt: now(), updatedAt: now() };
        state.movies.unshift(m);
        recordMovie("MOVIE_CREATED", m, { afterState: "DRAFT" });
        return json(m, 201);
      }
      const movieMatch = path.match(/^\/admin\/movies\/([^/]+)(\/images\/(poster|backdrop)|\/status)?$/);
      if (movieMatch) {
        const m = state.movies.find((x) => x.id === movieMatch[1]);
        if (!m) return json({ status: 404, code: "MOVIE_NOT_FOUND", message: "Movie not found" }, 404);
        const kind = movieMatch[3] as "poster" | "backdrop" | undefined;
        const touch = () => { m.version += 1; m.updatedAt = now(); };
        if (!movieMatch[2] && method === "GET") return json(m);
        if (!movieMatch[2] && method === "PUT") {
          const b = body();
          if (b.version !== m.version) {
            return json({ status: 409, code: "MOVIE_VERSION_CONFLICT", message: "Someone else changed this movie. Reload to see the latest version." }, 409);
          }
          Object.assign(m, fields(b));
          touch();
          recordMovie("MOVIE_UPDATED", m, { changedFields: ["title"] });
          return json(m);
        }
        if (kind && method === "PUT") {
          const raw = route.request().postDataBuffer()?.toString("latin1") ?? "";
          if (!/name="rightsConfirmed"\r\n\r\ntrue/.test(raw)) {
            return json({ status: 400, code: "RIGHTS_CONFIRMATION_REQUIRED", message: "Confirm you have the right to use this image" }, 400);
          }
          const credit = /name="credit"\r\n\r\n([^\r]*)/.exec(raw)?.[1] ?? null;
          m[kind] = { url: `/api/v1/catalogue/images/${mockUuid()}`, contentType: "image/jpeg", width: 600, height: 900, byteSize: 1000, credit };
          touch();
          recordMovie("MOVIE_UPDATED", m, { changedFields: [kind] });
          return json(m);
        }
        if (kind && method === "DELETE") {
          m[kind] = null;
          touch();
          return json(m);
        }
        if (movieMatch[2] === "/status" && method === "PATCH") {
          const { status, reason, version } = body();
          if (version !== m.version) return json({ status: 409, code: "MOVIE_VERSION_CONFLICT", message: "Someone else changed this movie." }, 409);
          if (status === "PUBLISHED" && !m.poster) return json({ status: 409, code: "MOVIE_POSTER_REQUIRED", message: "Upload a poster before publishing" }, 409);
          const action = status === "ARCHIVED" ? "MOVIE_ARCHIVED" : m.status === "ARCHIVED" ? "MOVIE_RESTORED" : "MOVIE_PUBLISHED";
          recordMovie(action, m, { reason, beforeState: m.status, afterState: status });
          m.status = status;
          if (status === "PUBLISHED") {
            m.publishedAt = now();
            m.firstPublishedAt ??= m.publishedAt;
          }
          touch();
          return json(m);
        }
        if (!movieMatch[2] && method === "DELETE") {
          if (m.status !== "DRAFT") return json({ status: 409, code: "MOVIE_NOT_DELETABLE", message: "Only drafts can be deleted" }, 409);
          state.movies = state.movies.filter((x) => x !== m);
          recordMovie("MOVIE_DELETED", m, { reason: body().reason, beforeState: "DRAFT" });
          return route.fulfill({ status: 204 });
        }
      }
    }

    // ---- SPEC-007 public catalogue, watchlist and reviews ----
    if (path.startsWith("/catalogue/images/")) {
      return route.fulfill({ status: 200, contentType: "image/png", body: PIXEL_PNG });
    }
    const published = () => state.movies.filter((m) => m.status === "PUBLISHED");
    const summary = (m: MockMovie) => ({ id: m.id, title: m.title, releaseDate: m.releaseDate, posterUrl: m.poster?.url ?? null });
    if (path === "/catalogue/movies") {
      const q = (url.searchParams.get("query") ?? "").toLowerCase();
      const limit = Number(url.searchParams.get("limit") ?? 20);
      return json({ results: published().filter((m) => !q || m.title.toLowerCase().includes(q)).slice(0, limit).map(summary) });
    }
    const publicMatch = path.match(/^\/catalogue\/movies\/([^/]+)(\/reviews)?$/);
    if (publicMatch) {
      const m = published().find((x) => x.id === publicMatch[1]);
      if (!m) return json({ status: 404, code: "MOVIE_NOT_FOUND", message: "Movie not found" }, 404);
      if (!publicMatch[2]) {
        return json({ id: m.id, title: m.title, overview: m.overview, releaseDate: m.releaseDate, runtimeMinutes: m.runtimeMinutes,
          genres: m.genres, trailerYoutubeKey: m.trailerYoutubeKey, posterUrl: m.poster?.url ?? null, posterCredit: m.poster?.credit ?? null,
          backdropUrl: m.backdrop?.url ?? null, backdropCredit: m.backdrop?.credit ?? null, publishedAt: m.publishedAt });
      }
      if (method === "POST") {
        const { rating, content } = body();
        const r = { id: mockUuid(), catalogueMovieId: m.id, rating, content };
        state.catalogueReviews.push(r);
        return json({ ...r, movieSource: "CATALOGUE", tmdbMovieId: null, authorDisplayName: "PlainUser", createdAt: now(),
          updatedAt: now(), isOwner: true, hiddenByModerator: false }, 201);
      }
      const items = state.catalogueReviews.filter((r) => r.catalogueMovieId === m.id).map((r) => ({
        ...r, movieSource: "CATALOGUE", tmdbMovieId: null, authorDisplayName: "PlainUser", createdAt: now(), updatedAt: now(),
        isOwner: state.role !== null, hiddenByModerator: false }));
      const avg = items.length ? items.reduce((a, r) => a + r.rating, 0) / items.length : null;
      return json({ averageRating: avg, reviewCount: items.length, reviews: paged(items) });
    }
    const watchMatch = path.match(/^\/users\/me\/watchlist\/catalogue\/([^/]+)(\/status)?$/);
    if (watchMatch && state.role) {
      const id = watchMatch[1];
      if (watchMatch[2]) return json({ movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: id, inWatchlist: state.watchlist.includes(id) });
      state.watchlist = state.watchlist.filter((x) => x !== id);
      return route.fulfill({ status: 204 });
    }
    if (path === "/users/me/watchlist" && state.role) {
      if (method === "POST") {
        state.watchlist.unshift(body().catalogueMovieId);
        return json({ id: mockUuid() }, 201);
      }
      return json(paged(state.watchlist.map((id) => {
        const m = published().find((x) => x.id === id)!;
        return { id: `w-${id}`, movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: id, movieTitle: m.title,
          posterPath: null, posterUrl: m.poster?.url ?? null, releaseYear: 2026, createdAt: now() };
      })));
    }

    if (path.startsWith("/movies/collections/") || path === "/movies/search" || path === "/movies/discover") {
      return json(paged([movie(550, "Fight Club"), movie(680, "Pulp Fiction"), movie(13, "Forrest Gump")]));
    }
    if (path === "/movies/genres") return json([{ id: 18, name: "Drama" }]);
    return route.fulfill({ status: 404, contentType: "application/json", body: "{}" });
  });
  await page.route(/^https:\/\/(image\.tmdb\.org|www\.youtube-nocookie\.com)\//, (r) => r.abort());
  return state;
}

/** Presses Tab until `target` has focus, proving it is reachable by keyboard. */
export async function tabTo(page: Page, target: Locator, max = 120): Promise<void> {
  await expect(target).toBeVisible();
  for (let i = 0; i < max; i++) {
    await page.keyboard.press("Tab");
    if (await target.evaluate((el) => el === document.activeElement)) return;
  }
  throw new Error(`Not reachable with Tab within ${max} presses: ${target}`);
}

export const horizontalOverflow = (page: Page) =>
  page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
