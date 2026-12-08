import { expect, test } from "@playwright/test";
import { mockAdminApi, publishedMovie, tabTo } from "./admin-mocks";

test("TC-138: a USER saves and reviews a catalogue entry, sees it on /watchlist, and cannot open /admin/movies", async ({ page }) => {
  test.setTimeout(90_000);
  const state = await mockAdminApi(page, "USER");
  const entry = publishedMovie("Harbour Lights");
  state.movies.push(entry);
  await page.setViewportSize({ width: 1280, height: 900 });

  await page.goto(`/movies/custom/${entry.id}`);
  await expect(page.getByRole("heading", { level: 1, name: "Harbour Lights" })).toBeVisible();
  const add = page.getByRole("button", { name: "Add Harbour Lights to watchlist" });
  await tabTo(page, add);
  await page.keyboard.press("Enter");
  await expect(page.getByRole("button", { name: "Remove Harbour Lights from watchlist" })).toHaveAttribute("aria-pressed", "true");
  expect(state.watchlist).toEqual([entry.id]);

  await page.getByRole("radio", { name: "4 stars" }).click();
  await page.getByRole("button", { name: "Submit Review" }).click();
  await expect(page.getByText(/1 review|PlainUser/).first()).toBeVisible();
  expect(state.catalogueReviews).toHaveLength(1);

  await page.goto("/watchlist");
  const link = page.getByRole("link", { name: "Harbour Lights poster" });
  await expect(link).toHaveAttribute("href", `/movies/custom/${entry.id}`);

  state.adminRequests.length = 0;
  await page.goto("/admin/movies");
  await expect(page.getByRole("heading", { name: "Access denied" })).toBeVisible();
  expect(state.adminRequests).toEqual([]);
});
