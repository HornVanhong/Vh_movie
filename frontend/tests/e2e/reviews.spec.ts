import path from "path";
import { expect, test } from "@playwright/test";

test.describe("Movie Reviews E2E Flow (TC-046)", () => {
  test("guest views public reviews; signed-in user creates, edits, and deletes own review on /movies/550", async ({
    page,
  }) => {
    let authenticated = false;
    let reviews: Array<{
      id: string;
      tmdbMovieId: number;
      authorDisplayName: string;
      rating: number;
      content: string | null;
      createdAt: string;
      updatedAt: string;
      userId: string;
    }> = [
      {
        id: "rev-other",
        tmdbMovieId: 550,
        authorDisplayName: "CriticOne",
        rating: 4,
        content: "Bold cinematography and soundtrack.",
        createdAt: "2026-12-07T10:00:00Z",
        updatedAt: "2026-12-07T10:00:00Z",
        userId: "u-other",
      },
    ];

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
          id: "u-me",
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
          id: "u-me",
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

    await page.route("**/api/v1/users/me/watchlist/550/status", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ tmdbMovieId: 550, inWatchlist: false }),
      });
    });

    await page.route("**/api/v1/movies/550/reviews*", async (route) => {
      const method = route.request().method();
      if (method === "GET") {
        const avg =
          reviews.length > 0
            ? Math.round(
                (reviews.reduce((acc, r) => acc + r.rating, 0) / reviews.length) * 10
              ) / 10
            : null;
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify({
            averageRating: avg,
            reviewCount: reviews.length,
            reviews: {
              items: reviews.map((r) => ({
                id: r.id,
                tmdbMovieId: r.tmdbMovieId,
                authorDisplayName: r.authorDisplayName,
                rating: r.rating,
                content: r.content,
                createdAt: r.createdAt,
                updatedAt: r.updatedAt,
                isOwner: authenticated && r.userId === "u-me",
              })),
              page: 1,
              size: 10,
              totalItems: reviews.length,
              totalPages: reviews.length > 0 ? 1 : 0,
            },
          }),
        });
        return;
      }

      if (method === "POST") {
        const body = route.request().postDataJSON() as {
          rating: number;
          content: string | null;
        };
        const created = {
          id: "rev-mine",
          tmdbMovieId: 550,
          authorDisplayName: "PortfolioUser",
          rating: body.rating,
          content: body.content,
          createdAt: "2026-12-07T12:00:00Z",
          updatedAt: "2026-12-07T12:00:00Z",
          userId: "u-me",
        };
        reviews = [created, ...reviews];
        await route.fulfill({
          status: 201,
          contentType: "application/json",
          body: JSON.stringify({
            id: created.id,
            tmdbMovieId: created.tmdbMovieId,
            authorDisplayName: created.authorDisplayName,
            rating: created.rating,
            content: created.content,
            createdAt: created.createdAt,
            updatedAt: created.updatedAt,
            isOwner: true,
          }),
        });
        return;
      }

      await route.fulfill({ status: 405 });
    });

    await page.route("**/api/v1/reviews/rev-mine", async (route) => {
      const method = route.request().method();
      if (method === "PATCH") {
        const body = route.request().postDataJSON() as {
          rating?: number;
          content?: string | null;
        };
        reviews = reviews.map((r) =>
          r.id === "rev-mine"
            ? {
                ...r,
                rating: body.rating ?? r.rating,
                content: body.content !== undefined ? body.content : r.content,
                updatedAt: "2026-12-07T12:05:00Z",
              }
            : r
        );
        const updated = reviews.find((r) => r.id === "rev-mine")!;
        await route.fulfill({
          status: 200,
          contentType: "application/json",
          body: JSON.stringify({
            id: updated.id,
            tmdbMovieId: updated.tmdbMovieId,
            authorDisplayName: updated.authorDisplayName,
            rating: updated.rating,
            content: updated.content,
            createdAt: updated.createdAt,
            updatedAt: updated.updatedAt,
            isOwner: true,
          }),
        });
        return;
      }
      if (method === "DELETE") {
        reviews = reviews.filter((r) => r.id !== "rev-mine");
        await route.fulfill({ status: 204 });
      }
    });

    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/movies/550");

    // Guest sees public reviews + login CTA without edit/delete controls
    await expect(page.getByText("Bold cinematography and soundtrack.")).toBeVisible();
    await expect(page.getByText("4.0 / 5")).toBeVisible();
    await expect(page.getByRole("link", { name: /Sign in to write a review/i })).toBeVisible();
    await expect(page.getByRole("button", { name: /^Edit$/i })).toHaveCount(0);

    await page.getByRole("link", { name: /Sign in to write a review/i }).click();
    await expect(page).toHaveURL(/\/login\?next=%2Fmovies%2F550/);

    await page.getByLabel("Email address").fill("portfolio.user@example.com");
    await page.getByLabel("Password", { exact: true }).fill("Password123!");
    await page.getByRole("button", { name: /^Sign In$/i }).click();

    await expect(page).toHaveURL(/\/movies\/550$/);

    // Submit 5-star review
    await page.getByRole("radio", { name: "5 stars" }).click();
    await page
      .getByLabel(/Review notes/i)
      .fill("Incredible script and relentless pacing.");
    await page.getByRole("button", { name: /Submit Review/i }).click();

    await expect(page.getByText("Incredible script and relentless pacing.")).toBeVisible();
    await expect(page.getByText("4.5 / 5")).toBeVisible();
    await expect(page.getByText("Your review")).toBeVisible();

    // Edit review
    await page.getByRole("button", { name: /^Edit$/i }).click();
    await page
      .getByLabel("Edit review notes")
      .fill("Even better on rewatch — unforgettable finale.");
    await page.getByRole("button", { name: /Save Changes/i }).click();

    await expect(
      page.getByText("Even better on rewatch — unforgettable finale.")
    ).toBeVisible();
    await expect(page.getByText("(Edited)")).toBeVisible();

    const reviewsSection = page.getByRole("region", { name: /Community Reviews/i });
    if (process.env.SCREENSHOT_DIR) {
      await reviewsSection.scrollIntoViewIfNeeded();
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase8-reviews.png"),
        fullPage: false,
      });
    }

    // Delete review
    await page.getByRole("button", { name: /^Delete$/i }).click();
    await page.getByRole("button", { name: /Confirm Delete/i }).click();

    await expect(
      page.getByText("Even better on rewatch — unforgettable finale.")
    ).toHaveCount(0);
    await expect(page.getByText("4.0 / 5")).toBeVisible();
  });
});
