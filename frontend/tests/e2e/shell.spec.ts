import { expect, test } from "@playwright/test";

test.describe("Phase 3 Shell & Responsive Navigation (TC-006, TC-007)", () => {
  test("renders home shell, navigation, and TMDB attribution across desktop and mobile", async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/");

    await expect(page.getByRole("heading", { name: /Discover films worth watching/i })).toBeVisible();
    await expect(
      page.getByText(/This product uses the TMDB API but is not endorsed or certified by TMDB\./i)
    ).toBeVisible();

    await page.setViewportSize({ width: 375, height: 812 });
    const toggle = page.getByRole("button", { name: /navigation menu/i });
    await expect(toggle).toBeVisible();
    await toggle.click();
    await expect(page.getByRole("navigation", { name: "Mobile navigation" })).toBeVisible();
  });
});
