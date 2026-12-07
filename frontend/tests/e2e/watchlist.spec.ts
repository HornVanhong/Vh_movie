import path from "path";
import { expect, test } from "@playwright/test";

test.describe("Personal Watchlist E2E Flow (TC-039)", () => {
  test("redirects anonymous /watchlist, toggles watchlist on /movies/550, verifies /watchlist, and removes", async ({
    page,
  }) => {
    let authenticated = false;
    let savedItems: Array<{
      id: string;
      tmdbMovieId: number;
      movieTitle: string;
      posterPath: string | null;
      releaseYear: number | null;
      createdAt: string;
    }> = [];

    await page.route("**/api/v1/auth/csrf", async (route) => {
      await route.fulfill({
        status: 204,
        headers: {
          "Set-Cookie": "XSRF-TOKEN=e2e-csrf-token; Path=/; SameSite=Lax",
        },
      });
    });

    await page.route("**/api/v1/auth/login", async (route) => {
      authenticated = true;
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        headers: {
          "Set-Cookie": "XSRF-TOKEN=e2e-csrf-token; Path=/; SameSite=Lax",
        },
        body: JSON.stringify({
          id: "00000000-0000-0000-0000-000000000001",
          email: "portfolio.user@example.com",
          displayName: "PortfolioUser",
          role: "USER",
        }),
      });
    });

    await page.route("**/api/v1/auth/refresh", async (route) => {
      await route.fulfill({ status: authenticated ? 200 : 401 });
    });

    await page.route("**/api/v1/users/me", async (route) => {
      if (!authenticated) {
        await route.fulfill({ status: 401 });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          id: "00000000-0000-0000-0000-000000000001",
          email: "portfolio.user@example.com",
          displayName: "PortfolioUser",
          role: "USER",
        }),
      });
    });

    await page.route("**/api/v1/movies/550", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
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
          videos: [],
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

    await page.route("**/api/v1/users/me/watchlist/550/status", async (route) => {
      const inWatchlist = savedItems.some((item) => item.tmdbMovieId === 550);
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ tmdbMovieId: 550, inWatchlist }),
      });
    });

    await page.route("**/api/v1/users/me/watchlist", async (route) => {
      if (route.request().method() === "POST") {
        const created = {
          id: "00000000-0000-0000-0000-000000000101",
          tmdbMovieId: 550,
          movieTitle: "Fight Club",
          posterPath: null,
          releaseYear: 1999,
          createdAt: "2026-12-07T12:00:00Z",
        };
        savedItems = [created];
        await route.fulfill({
          status: 201,
          contentType: "application/json",
          body: JSON.stringify(created),
        });
        return;
      }
      await route.fulfill({ status: 405 });
    });

    await page.route("**/api/v1/users/me/watchlist?*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          items: savedItems,
          page: 1,
          size: 20,
          totalItems: savedItems.length,
          totalPages: savedItems.length > 0 ? 1 : 0,
        }),
      });
    });

    await page.route("**/api/v1/users/me/watchlist/550", async (route) => {
      savedItems = [];
      await route.fulfill({ status: 204 });
    });

    await page.setViewportSize({ width: 1280, height: 800 });

    // Anonymous /watchlist redirects to /login?next=/watchlist
    await page.goto("/watchlist");
    await expect(page).toHaveURL(/\/login\?next=%2Fwatchlist|\/login\?next=\/watchlist/);

    // Sign in and navigate back to /watchlist, then /movies/550
    await page.getByLabel("Email address").fill("portfolio.user@example.com");
    await page.getByLabel("Password", { exact: true }).fill("Password123!");
    await page.getByRole("button", { name: /^Sign In$/i }).click();

    await expect(page).toHaveURL(/\/watchlist$/);
    await expect(page.getByRole("heading", { name: "Your watchlist is empty" })).toBeVisible();

    await page.goto("/movies/550");
    await page.getByRole("button", { name: /Add Fight Club to watchlist/i }).click();
    await expect(
      page.getByRole("button", { name: /Remove Fight Club from watchlist/i })
    ).toBeVisible();

    await page.goto("/watchlist");
    await expect(page.getByText("Fight Club")).toBeVisible();
    await expect(page.getByText("1 movie saved")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase8-watchlist.png"),
        fullPage: false,
      });
    }

    await page.getByRole("button", { name: /Remove Fight Club from watchlist/i }).click();
    await expect(page.getByRole("heading", { name: "Your watchlist is empty" })).toBeVisible();
  });
});
