import path from "path";
import { expect, test } from "@playwright/test";

function collectionPayload(prefix: string, baseId: number) {
  return {
    items: [1, 2, 3, 4].map((offset) => ({
      tmdbMovieId: baseId + offset,
      title: `${prefix} Movie ${offset}`,
      overview: `An atmospheric story for ${prefix} Movie ${offset}.`,
      posterPath: `/mock-poster-${baseId + offset}.jpg`,
      backdropPath: `/mock-backdrop-${baseId + offset}.jpg`,
      releaseDate: "2025-04-10",
      voteAverage: 8.2,
      genreIds: [28, 18],
    })),
    page: 1,
    size: 4,
    totalItems: 4,
    totalPages: 1,
  };
}

test.describe("Homepage & Movie Discovery (TC-011, TC-006)", () => {
  test("displays Hero and all 4 collections, supports error retry, and adapts across viewports", async ({
    page,
  }) => {
    let popularAttempts = 0;

    await page.route("**/api/v1/users/me", async (route) => {
      await route.fulfill({ status: 401 });
    });

    await page.route("**/api/v1/auth/refresh", async (route) => {
      await route.fulfill({ status: 401 });
    });

    // The "From VH Movie" section (SPEC-007) has no entries here, so it stays hidden.
    await page.route("**/api/v1/catalogue/movies*", async (route) => {
      await route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ results: [] }) });
    });

    await page.route("**/_next/image*", async (route) => {
      const reqUrl = route.request().url();
      const isBackdrop = reqUrl.includes("mock-backdrop");
      const svg = isBackdrop
        ? `<svg xmlns="http://www.w3.org/2000/svg" width="1280" height="720"><defs><linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#7f1d1d"/><stop offset="55%" stop-color="#18181b"/><stop offset="100%" stop-color="#09090b"/></linearGradient></defs><rect width="1280" height="720" fill="url(#bg)"/><circle cx="960" cy="240" r="240" fill="#ef4444" opacity="0.22"/></svg>`
        : `<svg xmlns="http://www.w3.org/2000/svg" width="500" height="750"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#991b1b"/><stop offset="50%" stop-color="#27272a"/><stop offset="100%" stop-color="#09090b"/></linearGradient></defs><rect width="500" height="750" fill="url(#g)"/><circle cx="250" cy="310" r="95" fill="#ef4444" opacity="0.28"/></svg>`;
      await route.fulfill({ status: 200, contentType: "image/svg+xml", body: svg });
    });

    await page.route("**/api/v1/movies/collections/**", async (route) => {
      const url = route.request().url();
      if (url.includes("/trending")) {
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify(collectionPayload("Trending", 100)),
        });
        return;
      }
      if (url.includes("/popular")) {
        popularAttempts += 1;
        if (popularAttempts === 1) {
          await route.fulfill({
            status: 502,
            contentType: "application/json",
            body: JSON.stringify({
              code: "UPSTREAM_PROVIDER_ERROR",
              message: "Movie catalogue temporarily unavailable",
            }),
          });
          return;
        }
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify(collectionPayload("Popular", 200)),
        });
        return;
      }
      if (url.includes("/top-rated")) {
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify(collectionPayload("Top Rated", 300)),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          items: [],
          page: 1,
          size: 0,
          totalItems: 0,
          totalPages: 0,
        }),
      });
    });

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/");

    await expect(
      page.getByRole("heading", { name: "Trending Movie 1", level: 1 })
    ).toBeVisible();
    await expect(
      page.getByRole("heading", { name: "Trending This Week", exact: true })
    ).toBeVisible();
    await expect(
      page.getByRole("heading", { name: "Popular Movies", exact: true })
    ).toBeVisible();
    await expect(
      page.getByRole("heading", { name: "Top Rated", exact: true })
    ).toBeVisible();
    await expect(
      page.getByRole("heading", { name: "Upcoming Releases", exact: true })
    ).toBeVisible();

    await expect(page.getByText("Could not load Popular Movies")).toBeVisible();
    await page.getByRole("button", { name: /Retry/i }).click();
    await expect(page.getByText("Popular Movie 1")).toBeVisible();

    await expect(
      page.getByText("No movies available in Upcoming Releases right now.")
    ).toBeVisible();

    // Spotlight switcher keyboard/click interaction
    await page.getByRole("button", { name: /Spotlight 2: Trending Movie 2/i }).click();
    await expect(
      page.getByRole("heading", { name: "Trending Movie 2", level: 1 })
    ).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase5-homepage-desktop.png"),
        fullPage: true,
      });
    }

    // Verify no horizontal page overflow at desktop and mobile viewports
    const desktopOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(desktopOverflow).toBe(false);

    await page.setViewportSize({ width: 375, height: 812 });
    await page.evaluate(() => window.scrollTo(0, 0));
    const mobileOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(mobileOverflow).toBe(false);

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase5-homepage-mobile.png"),
        fullPage: false,
      });
    }
  });
});
