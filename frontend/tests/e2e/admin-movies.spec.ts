import { expect, test } from "@playwright/test";
import { mockAdminApi, tabTo } from "./admin-mocks";

const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=", "base64"
);

test.describe("Admin movie catalogue (SPEC-007)", () => {
  test("TC-136: keyboard-only — add, upload poster, publish, see it publicly, archive", async ({ page }) => {
    test.setTimeout(120_000);
    const state = await mockAdminApi(page, "ADMIN");
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/admin");
    await expect(page.getByRole("heading", { level: 1, name: "Overview" })).toBeVisible();
    await expect(page.getByText("Published movies", { exact: true })).toBeVisible();

    const adminNav = page.getByRole("navigation", { name: "Admin" });
    await tabTo(page, adminNav.getByRole("link", { name: "Movies" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("heading", { level: 1, name: "Movies" })).toBeVisible();
    await expect(page.getByText("No movies match these filters.")).toBeVisible();

    await tabTo(page, page.getByRole("link", { name: "Add movie" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("heading", { level: 1, name: "Add movie" })).toBeVisible();
    await tabTo(page, page.getByLabel(/^Title/));
    await page.keyboard.type("Harbour Lights");
    await tabTo(page, page.getByLabel("Drama"));
    await page.keyboard.press("Space");
    await tabTo(page, page.getByLabel("YouTube trailer URL"));
    await page.keyboard.type("https://youtu.be/dQw4w9WgXcQ");
    await tabTo(page, page.getByRole("button", { name: "Create draft" }));
    await page.keyboard.press("Enter");

    await expect(page).toHaveURL(/\/admin\/movies\/00000000-/);
    await expect(page.getByRole("heading", { level: 1, name: "Edit: Harbour Lights" })).toBeVisible();
    const id = state.movies[0].id;

    // Poster upload: the file input opens the chooser with Space; the rights box is required.
    const fileInput = page.getByLabel("Choose poster");
    await tabTo(page, fileInput);
    const chooser = page.waitForEvent("filechooser");
    await page.keyboard.press("Space");
    await (await chooser).setFiles({ name: "poster.png", mimeType: "image/png", buffer: PNG });
    const poster = page.getByRole("form", { name: "Upload poster" });
    await tabTo(page, poster.getByLabel(/I confirm VH Movie has the right/));
    await page.keyboard.press("Space");
    await tabTo(page, page.getByRole("button", { name: "Upload poster" }));
    await page.keyboard.press("Enter");
    await expect(page.getByText("Poster uploaded.")).toBeVisible();
    await expect(page.getByRole("img", { name: "Current poster for Harbour Lights" })).toBeVisible();

    await tabTo(page, page.getByRole("button", { name: "Publish" }));
    await page.keyboard.press("Enter");
    const dialog = page.getByRole("dialog", { name: "Publish movie" });
    await expect(dialog).toBeVisible();
    await page.keyboard.type("Ready for launch");
    await tabTo(page, dialog.getByRole("button", { name: "Publish" }));
    await page.keyboard.press("Enter");
    await expect(dialog).toBeHidden();
    await expect(page.getByText("This movie is public.")).toBeVisible();

    // Public surfaces.
    await page.goto("/");
    const homeCard = page.getByRole("link", { name: /Harbour Lights, 2026|Harbour Lights, Added by VH Movie/ });
    await expect(homeCard).toBeVisible();
    await expect(homeCard).toHaveAttribute("href", `/movies/custom/${id}`);

    await page.goto("/search?query=harbour");
    const block = page.locator("section", { has: page.getByRole("heading", { name: "From VH Movie" }) });
    await expect(block.getByRole("link", { name: /Harbour Lights/ })).toBeVisible();

    await page.goto(`/movies/custom/${id}`);
    await expect(page.getByRole("heading", { level: 1, name: "Harbour Lights" })).toBeVisible();
    await expect(page.getByText("Added by VH Movie")).toBeVisible();
    await tabTo(page, page.getByRole("button", { name: "Watch Trailer" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toBeHidden();

    // Archive, then the public page is gone.
    await page.goto(`/admin/movies/${id}`);
    await tabTo(page, page.getByRole("button", { name: "Archive" }));
    await page.keyboard.press("Enter");
    const archive = page.getByRole("dialog", { name: "Archive movie" });
    await page.keyboard.type("Rights expired");
    await tabTo(page, archive.getByRole("button", { name: "Archive" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("button", { name: "Restore" })).toBeVisible();

    await page.goto(`/movies/custom/${id}`);
    await expect(page.getByRole("heading", { level: 1, name: "Movie not found" })).toBeVisible();

    await page.goto("/admin/audit-log");
    await expect(page.getByRole("cell", { name: "Movie archived" })).toBeVisible();
    await expect(page.getByText("Changed: poster")).toBeVisible();
  });
});
