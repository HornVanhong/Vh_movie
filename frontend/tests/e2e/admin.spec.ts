import { expect, test } from "@playwright/test";
import { mockAdminApi, tabTo } from "./admin-mocks";

test.describe("Admin portal (SPEC-006)", () => {
  test("TC-100: keyboard-only admin flow — sign in, overview, suspend a user, hide a review, read the audit log", async ({ page }) => {
    test.setTimeout(90_000);
    await mockAdminApi(page, null);
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/login");

    await tabTo(page, page.getByLabel("Email address"));
    await page.keyboard.type("admin@example.com");
    await tabTo(page, page.getByLabel("Password", { exact: true }));
    await page.keyboard.type("Password123!");
    await page.keyboard.press("Enter");
    await expect(page).toHaveURL(/\/account$/);

    const header = page.locator("header");
    await tabTo(page, header.getByRole("link", { name: "Admin", exact: true }));
    await page.keyboard.press("Enter");
    await expect(page).toHaveURL(/\/admin$/);
    await expect(page.getByRole("heading", { level: 1, name: "Overview" })).toBeVisible();
    await expect(page.getByText("Total users", { exact: true })).toBeVisible();

    const adminNav = page.getByRole("navigation", { name: "Admin" });
    await expect(adminNav.getByRole("link", { name: "Overview" })).toHaveAttribute("aria-current", "page");
    await tabTo(page, adminNav.getByRole("link", { name: "Users" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("heading", { level: 1, name: "Users" })).toBeVisible();

    await tabTo(page, page.getByLabel("Email or display name"));
    await page.keyboard.type("ann");
    await page.keyboard.press("Enter");
    await expect(page.getByRole("cell", { name: "bob@example.com" })).toBeHidden();

    const suspend = page.getByRole("button", { name: "Suspend ann@example.com" });
    await tabTo(page, suspend);
    await page.keyboard.press("Enter");
    const dialog = page.getByRole("dialog", { name: "Suspend user" });
    await expect(dialog).toBeVisible();
    await expect(dialog.getByLabel("Reason (required)")).toBeFocused();
    await expect(dialog.getByRole("button", { name: "Suspend" })).toBeDisabled();
    await page.keyboard.type("Spam reviews");
    await tabTo(page, dialog.getByRole("button", { name: "Suspend" }), 6);
    await page.keyboard.press("Enter");
    await expect(dialog).toBeHidden();
    await expect(page.getByRole("button", { name: "Reactivate ann@example.com" })).toBeFocused();

    await tabTo(page, adminNav.getByRole("link", { name: "Reviews" }));
    await page.keyboard.press("Enter");
    await expect(page.getByRole("heading", { level: 1, name: "Reviews" })).toBeVisible();
    await tabTo(page, page.getByRole("button", { name: "Hide review by Bob for movie 550" }));
    await page.keyboard.press("Enter");
    const hideDialog = page.getByRole("dialog", { name: "Hide review" });
    await expect(hideDialog.getByLabel("Reason (required)")).toBeFocused();
    await page.keyboard.type("Abusive language");
    await tabTo(page, hideDialog.getByRole("button", { name: "Hide review" }), 6);
    await page.keyboard.press("Enter");
    await expect(hideDialog).toBeHidden();
    await expect(page.getByRole("article", { name: "Review by Bob for movie 550" }).getByText("Hidden", { exact: true })).toBeVisible();

    await tabTo(page, adminNav.getByRole("link", { name: "Audit log" }));
    await page.keyboard.press("Enter");
    const rows = page.getByRole("table", { name: "Audit log entries, newest first" }).getByRole("row");
    await expect(rows).toHaveCount(4); // header + 2 new entries + bootstrap entry
    await expect(rows.nth(1)).toContainText("Review hidden");
    await expect(rows.nth(1)).toContainText("Abusive language");
    await expect(rows.nth(2)).toContainText("User suspended");
    await expect(rows.nth(2)).toContainText("Spam reviews");
  });

  test("TC-102: signed out sees sign-in; USER sees Access denied with no admin requests; Admin link only for ADMIN", async ({ page }) => {
    const state = await mockAdminApi(page, null);
    await page.setViewportSize({ width: 1280, height: 900 });

    await page.goto("/admin/users");
    await expect(page.getByRole("heading", { name: "Sign in required" })).toBeVisible();
    await expect(page.getByRole("link", { name: "Sign in", exact: true })).toHaveAttribute("href", "/login?next=%2Fadmin%2Fusers");

    state.role = "USER";
    await page.goto("/admin/users");
    await expect(page.getByRole("heading", { name: "Access denied" })).toBeVisible();
    await expect(page.locator("header").getByRole("link", { name: "Admin", exact: true })).toHaveCount(0);
    await page.waitForTimeout(500);
    expect(state.adminRequests).toEqual([]);

    await page.setViewportSize({ width: 375, height: 812 });
    await page.getByRole("button", { name: "Open navigation menu" }).click();
    await expect(page.getByRole("navigation", { name: "Mobile navigation" }).getByRole("link", { name: "Admin", exact: true })).toHaveCount(0);

    state.role = "ADMIN";
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/");
    await expect(page.locator("header").getByRole("link", { name: "Admin", exact: true })).toHaveAttribute("href", "/admin");
    await page.setViewportSize({ width: 375, height: 812 });
    await page.getByRole("button", { name: "Open navigation menu" }).click();
    await expect(page.getByRole("navigation", { name: "Mobile navigation" }).getByRole("link", { name: "Admin", exact: true })).toBeVisible();
  });
});
