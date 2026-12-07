import path from "path";
import { expect, test } from "@playwright/test";

function mockMoviePage(prefix: string, pageNum: number, totalPages = 2) {
  return {
    items: [1, 2, 3, 4, 5].map((idx) => ({
      tmdbMovieId: pageNum * 100 + idx,
      title: `${prefix} ${idx}`,
      overview: `Overview for ${prefix} ${idx}`,
      posterPath: `/mock-poster-${pageNum * 100 + idx}.jpg`,
      backdropPath: `/mock-backdrop-${pageNum * 100 + idx}.jpg`,
      releaseDate: "2024-03-15",
      voteAverage: 8.3,
      genreIds: [28, 878],
    })),
    page: pageNum,
    size: 5,
    totalItems: totalPages * 5,
    totalPages,
  };
}

test.describe("Search, Discover, and Movie Detail (TC-013, TC-018, TC-006)", () => {
  test.beforeEach(async ({ page }) => {
    await page.route("**/api/v1/users/me", async (route) => {
      await route.fulfill({ status: 401 });
    });

    await page.route("**/api/v1/auth/refresh", async (route) => {
      await route.fulfill({ status: 401 });
    });

    await page.route("**/_next/image*", async (route) => {
      const reqUrl = route.request().url();
      const isBackdrop = reqUrl.includes("mock-backdrop");
      const svg = isBackdrop
        ? `<svg xmlns="http://www.w3.org/2000/svg" width="1280" height="720"><defs><linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#7f1d1d"/><stop offset="55%" stop-color="#18181b"/><stop offset="100%" stop-color="#09090b"/></linearGradient></defs><rect width="1280" height="720" fill="url(#bg)"/><circle cx="960" cy="240" r="240" fill="#ef4444" opacity="0.22"/></svg>`
        : `<svg xmlns="http://www.w3.org/2000/svg" width="500" height="750"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#991b1b"/><stop offset="50%" stop-color="#27272a"/><stop offset="100%" stop-color="#09090b"/></linearGradient></defs><rect width="500" height="750" fill="url(#g)"/><circle cx="250" cy="310" r="95" fill="#ef4444" opacity="0.28"/></svg>`;
      await route.fulfill({ status: 200, contentType: "image/svg+xml", body: svg });
    });
  });

  test("searches movies, handles empty & pagination, and prevents overflow", async ({
    page,
  }) => {
    await page.route("**/api/v1/movies/search*", async (route) => {
      const url = new URL(route.request().url());
      const q = url.searchParams.get("query") ?? "";
      const pg = Number(url.searchParams.get("page") ?? "1");

      if (q.toLowerCase().includes("zzzz")) {
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify({ items: [], page: 1, size: 0, totalItems: 0, totalPages: 0 }),
        });
        return;
      }

      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify(mockMoviePage(`Result for ${q} P${pg}`, pg, 2)),
      });
    });

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/search");

    const input = page.getByLabel("Movie title search");
    await input.fill("Dune");

    await expect(page.getByText("Result for Dune P1 1")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase6-search.png"),
        fullPage: false,
      });
    }

    await page.getByRole("button", { name: "Next page" }).click();
    await expect(page.getByText("Result for Dune P2 1")).toBeVisible();

    await input.fill("zzzznone");
    await expect(page.getByText(/No movies found for/i)).toBeVisible();

    await page.setViewportSize({ width: 375, height: 812 });
    const mobileOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(mobileOverflow).toBe(false);
  });

  test("filters by genre, sorts, and clears filters on /discover", async ({ page }) => {
    await page.route("**/api/v1/movies/genres", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify([
          { id: 28, name: "Action" },
          { id: 878, name: "Science Fiction" },
          { id: 18, name: "Drama" },
        ]),
      });
    });

    await page.route("**/api/v1/movies/discover*", async (route) => {
      const url = new URL(route.request().url());
      const genreId = url.searchParams.get("genreId");
      const sortBy = url.searchParams.get("sortBy") ?? "popularity.desc";
      const label = genreId === "878" ? `Sci-Fi (${sortBy})` : "Discover Title";
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify(mockMoviePage(label, 1, 1)),
      });
    });

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/discover");

    await expect(page.getByText("Discover Title 1")).toBeVisible();

    await page.getByRole("button", { name: "Science Fiction" }).click();
    await expect(page.getByText("Sci-Fi (popularity.desc) 1")).toBeVisible();

    await page.getByLabel("Sort movies by").selectOption("vote_average.desc");
    await expect(page.getByText("Sci-Fi (vote_average.desc) 1")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase6-discover.png"),
        fullPage: false,
      });
    }

    await page.getByRole("button", { name: /Clear filters/i }).click();
    await expect(page.getByText("Discover Title 1")).toBeVisible();
  });

  test("displays movie details, opens & closes trailer modal via Escape, and handles 404/invalid ID", async ({
    page,
  }) => {
    await page.route("**/api/v1/movies/550", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          tmdbMovieId: 550,
          title: "Fight Club",
          tagline: "Mischief. Mayhem. Soap.",
          overview: "An insomniac office worker and a devil-may-care soap maker form an underground fight club.",
          posterPath: "/mock-poster-550.jpg",
          backdropPath: "/mock-backdrop-550.jpg",
          releaseDate: "1999-10-15",
          runtimeMinutes: 139,
          voteAverage: 8.4,
          voteCount: 29000,
          genres: [
            { id: 18, name: "Drama" },
            { id: 53, name: "Thriller" },
          ],
          cast: [
            { id: 819, name: "Edward Norton", character: "The Narrator", profilePath: null },
            { id: 287, name: "Brad Pitt", character: "Tyler Durden", profilePath: null },
          ],
          videos: [
            {
              id: "v1",
              name: "Official Trailer",
              site: "YouTube",
              key: "SUXWAEX2jlg",
              type: "Trailer",
              official: true,
            },
          ],
        }),
      });
    });

    await page.route("**/api/v1/movies/550/reviews*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          averageRating: null,
          reviewCount: 0,
          reviews: { items: [], page: 1, size: 10, totalItems: 0, totalPages: 0 },
        }),
      });
    });

    await page.route("**/api/v1/movies/999999", async (route) => {
      await route.fulfill({
        status: 404,
        contentType: "application/json",
        body: JSON.stringify({ status: 404, code: "MOVIE_NOT_FOUND", message: "Not found" }),
      });
    });

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/movies/550");

    await expect(page.getByRole("heading", { name: "Fight Club", level: 1 })).toBeVisible();
    await expect(page.getByText("2h 19m")).toBeVisible();
    await expect(page.getByText("Edward Norton")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase6-movie-detail.png"),
        fullPage: true,
      });
    }

    await page.getByRole("button", { name: /Watch Trailer/i }).click();
    await expect(page.getByRole("dialog")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase6-trailer-modal.png"),
        fullPage: false,
      });
    }

    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toBeHidden();

    await page.goto("/movies/999999");
    await expect(page.getByRole("heading", { name: "Movie not found" })).toBeVisible();

    await page.goto("/movies/not-a-number");
    await expect(page.getByRole("heading", { name: "Movie not found" })).toBeVisible();
  });
});
