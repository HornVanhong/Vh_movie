import { expect, test, type Page } from "@playwright/test";

/**
 * NFR-004 regressions (BUG-001..BUG-007): every core route at 375/768/1280 in
 * signed-in and signed-out states, plus keyboard checks in a real browser.
 */

const ROUTES = ["/", "/discover", "/search", "/movies/550", "/login", "/register", "/watchlist", "/account"];
const VIEWPORTS = [
  { width: 375, height: 812 },
  { width: 768, height: 1024 },
  { width: 1280, height: 800 },
];

const USER = {
  id: "u-me",
  email: "e2e.user@example.com",
  displayName: "PortfolioUser",
  role: "USER",
};
const movie = (id: number, title: string) => ({
  tmdbMovieId: id,
  title,
  overview: "Synthetic overview.",
  posterPath: null,
  backdropPath: null,
  releaseDate: "1999-10-15",
  voteAverage: 8.1,
  genreIds: [18],
});
const paged = <T,>(items: T[]) => ({ items, page: 1, size: items.length, totalItems: items.length, totalPages: 1 });
const MOVIES = [movie(550, "Fight Club"), movie(680, "Pulp Fiction"), movie(13, "Forrest Gump")];

async function mockApi(page: Page, signedIn: boolean) {
  await page.route("**/api/v1/**", async (route) => {
    const path = new URL(route.request().url()).pathname.replace("/api/v1", "");
    const method = route.request().method();
    const json = (body: unknown, status = 200) =>
      route.fulfill({ status, contentType: "application/json", body: JSON.stringify(body) });

    if (path === "/auth/csrf") {
      return route.fulfill({ status: 204, headers: { "Set-Cookie": "XSRF-TOKEN=e2e; Path=/; SameSite=Lax" } });
    }
    if (path === "/auth/refresh") return route.fulfill({ status: signedIn ? 200 : 401 });
    if (path === "/users/me") return signedIn ? json(USER) : route.fulfill({ status: 401 });
    if (path.startsWith("/movies/collections/") || path === "/movies/search" || path === "/movies/discover") {
      return json(paged(MOVIES));
    }
    if (path === "/movies/genres") return json([{ id: 18, name: "Drama" }, { id: 28, name: "Action" }]);
    if (path === "/movies/550/reviews") {
      return json({ averageRating: null, reviewCount: 0, reviews: paged([]) });
    }
    if (path === "/movies/550") {
      return json({
        tmdbMovieId: 550,
        title: "Fight Club",
        tagline: "Mischief. Mayhem. Soap.",
        overview: "An insomniac office worker forms an underground fight club.",
        posterPath: null,
        backdropPath: null,
        releaseDate: "1999-10-15",
        runtimeMinutes: 139,
        voteAverage: 8.4,
        voteCount: 29000,
        genres: [{ id: 18, name: "Drama" }],
        cast: [],
        videos: [
          { id: "v1", name: "Official Trailer", site: "YouTube", key: "SUXWAEX2jlg", type: "Trailer", official: true },
        ],
      });
    }
    if (path === "/users/me/watchlist/550/status") return json({ tmdbMovieId: 550, inWatchlist: false });
    if (path === "/users/me/watchlist" && method === "GET") {
      return json(
        paged([{ id: "w1", tmdbMovieId: 550, movieTitle: "Fight Club", posterPath: null, releaseYear: 1999, createdAt: "2026-12-07T10:00:00Z" }])
      );
    }
    return route.fulfill({ status: 404, contentType: "application/json", body: "{}" });
  });
  // Keep runs offline and deterministic.
  await page.route(/^https:\/\/(image\.tmdb\.org|www\.youtube-nocookie\.com)\//, (r) => r.abort());
}

const horizontalOverflow = (page: Page) =>
  page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);

for (const signedIn of [false, true]) {
  test(`BUG-001: all 8 routes fit 375/768/1280 with no horizontal overflow (${signedIn ? "signed in" : "signed out"})`, async ({ page }) => {
    test.setTimeout(120_000);
    await mockApi(page, signedIn);
    for (const viewport of VIEWPORTS) {
      await page.setViewportSize(viewport);
      for (const route of ROUTES) {
        await page.goto(route);
        await expect(page.locator("main")).toBeVisible();
        await expect(page.getByRole("button", { name: /^(Open|Close) navigation menu$/ }).or(page.getByRole("navigation", { name: "Primary navigation" }))).toBeVisible();
        expect(await horizontalOverflow(page), `${route} @ ${viewport.width}px`).toBeLessThanOrEqual(0);

        if (viewport.width >= 768) {
          const header = page.locator("header");
          if (signedIn) {
            const signOut = header.getByRole("button", { name: "Sign out" });
            await expect(signOut, `${route} @ ${viewport.width}px`).toBeVisible();
            await expect(signOut).toContainText("Sign Out");
            const box = await signOut.boundingBox();
            expect(box && box.x + box.width).toBeLessThanOrEqual(viewport.width);
            expect(box?.height).toBeLessThanOrEqual(40); // label stays on one line
          } else {
            await expect(header.getByRole("link", { name: "Sign In" })).toBeVisible();
          }
        }
      }
    }
  });
}

test("BUG-001: signed-in navbar never overflows between 768px and 1023px, even with quick search focused", async ({ page }) => {
  await mockApi(page, true);
  await page.setViewportSize({ width: 768, height: 1024 });
  await page.goto("/account");
  await expect(page.locator("header").getByRole("button", { name: "Sign out" })).toBeVisible();
  for (let width = 768; width <= 1023; width += 15) {
    await page.setViewportSize({ width, height: 1024 });
    await page.getByRole("textbox", { name: "Quick search movies" }).focus();
    await page.waitForTimeout(200); // focus width transition
    expect(await horizontalOverflow(page), `${width}px`).toBeLessThanOrEqual(0);
  }
});

test("BUG-002: Tab stays inside the open trailer dialog; Escape closes it and restores focus", async ({ page }) => {
  await mockApi(page, false);
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto("/movies/550");
  const trigger = page.getByRole("button", { name: /Watch Trailer/i });
  await trigger.focus();
  await page.keyboard.press("Enter");
  await expect(page.getByRole("dialog")).toBeVisible();

  for (let i = 0; i < 8; i++) {
    await page.keyboard.press(i % 3 === 2 ? "Shift+Tab" : "Tab");
    const inDialog = await page.evaluate(() => Boolean(document.activeElement?.closest("[role=dialog]")));
    expect(inDialog, `focus step ${i}`).toBe(true);
  }

  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toBeHidden();
  await expect(trigger).toBeFocused();
});

test("BUG-003: empty login and register submits focus the first invalid field with a linked error", async ({ page }) => {
  await mockApi(page, false);
  await page.goto("/login");
  await page.getByRole("button", { name: /^Sign In$/ }).last().press("Enter");
  const email = page.getByLabel("Email address");
  await expect(email).toBeFocused();
  await expect(email).toHaveAttribute("aria-invalid", "true");
  await expect(email).toHaveAccessibleDescription("Enter a valid email address.");

  await page.goto("/register");
  await page.getByRole("button", { name: /Create Account/i }).last().press("Enter");
  const displayName = page.getByLabel("Display name");
  await expect(displayName).toBeFocused();
  await expect(displayName).toHaveAccessibleDescription(/Display name must be between 2 and 50 characters/);
});

test("BUG-004: star rating is one Tab stop and arrow keys change the rating", async ({ page }) => {
  await mockApi(page, true);
  await page.goto("/movies/550");
  const group = page.getByRole("radiogroup");
  await expect(group).toBeVisible();
  await group.getByRole("radio", { name: "1 star" }).focus();
  await page.keyboard.press("ArrowRight");
  await page.keyboard.press("ArrowRight");
  await expect(group.getByRole("radio", { name: "3 stars" })).toBeFocused();
  await expect(group.getByRole("radio", { name: "3 stars" })).toHaveAttribute("aria-checked", "true");
  await page.keyboard.press("Tab");
  const leftGroup = await page.evaluate(() => !document.activeElement?.closest("[role=radiogroup]"));
  expect(leftGroup).toBe(true);
});

test("BUG-005: Escape closes the mobile menu and returns focus to the toggle", async ({ page }) => {
  await mockApi(page, false);
  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto("/");
  const toggle = page.getByRole("button", { name: "Open navigation menu" });
  await toggle.focus();
  await page.keyboard.press("Enter");
  await expect(page.getByRole("navigation", { name: "Mobile navigation" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("navigation", { name: "Mobile navigation" })).toBeHidden();
  await expect(page.getByRole("button", { name: "Open navigation menu" })).toBeFocused();
});

test("BUG-006: footer shows the official TMDB logo asset and non-endorsement notice", async ({ page }) => {
  await mockApi(page, false);
  await page.goto("/");
  const logo = page.locator("footer").getByRole("img", { name: "TMDB (The Movie Database) logo" });
  await expect(logo).toBeVisible();
  await expect(logo).toHaveAttribute("src", /tmdb-logo-alt-short-blue\.svg/);
  const res = await page.request.get("/attribution/tmdb-logo-alt-short-blue.svg");
  expect(res.status()).toBe(200);
  expect(res.headers()["content-type"]).toContain("image/svg+xml");
  await expect(
    page.locator("footer").getByText("This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB.")
  ).toBeVisible();
  // The TMDB logo stays less prominent than the CineVault brand mark.
  const logoBox = await logo.boundingBox();
  const brandBox = await page.locator("header").getByRole("link", { name: /CineVault/ }).boundingBox();
  expect(logoBox!.height).toBeLessThan(brandBox!.height);
});

test("BUG-007: movie cards are named by title, year and rating rather than placeholder text", async ({ page }) => {
  await mockApi(page, false);
  await page.goto("/search?query=fight");
  await expect(page.getByRole("link", { name: "Fight Club, 1999, TMDB rating 8.1 out of 10" })).toBeVisible();
  await expect(page.getByRole("link", { name: /No Poster/ })).toHaveCount(0);
});
