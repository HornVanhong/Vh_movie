import { expect, test } from "@playwright/test";

test.describe("Phase 3 Shell & Responsive Navigation (TC-006, TC-007)", () => {
  test("renders navigation and TMDB attribution across desktop and mobile", async ({
    page,
  }) => {
    await page.route("**/api/v1/users/me", async (route) => {
      await route.fulfill({ status: 401 });
    });

    await page.route("**/api/v1/auth/refresh", async (route) => {
      await route.fulfill({ status: 401 });
    });

    await page.route("**/api/v1/movies/collections/**", async (route) => {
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

    await expect(page.getByRole("link", { name: /CineVault/i })).toBeVisible();
    await expect(
      page.getByText(/This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB\./i)
    ).toBeVisible();

    await page.setViewportSize({ width: 375, height: 812 });
    const toggle = page.getByRole("button", { name: /navigation menu/i });
    await expect(toggle).toBeVisible();
    await toggle.click();
    await expect(page.getByRole("navigation", { name: "Mobile navigation" })).toBeVisible();
  });
});
