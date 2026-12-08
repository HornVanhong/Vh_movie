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

export interface MockState {
  role: Role | null;
  adminRequests: string[];
}

export async function mockAdminApi(page: Page, initialRole: Role | null): Promise<MockState> {
  const state: MockState = { role: initialRole, adminRequests: [] };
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
          watchlistItems: 7, usersWithWatchlistItems: 2, generatedAt: now(),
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
