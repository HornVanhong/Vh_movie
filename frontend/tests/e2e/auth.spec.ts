import path from "path";
import { expect, test } from "@playwright/test";

test.describe("Authentication, Cookie Session, and Protected Account Flow (TC-033)", () => {
  test("redirects anonymous /account, registers, logs in, persists across reload, and logs out", async ({
    page,
  }) => {
    let loggedIn = false;
    const profile = {
      id: "00000000-0000-0000-0000-000000000001",
      email: "portfolio.user@example.com",
      displayName: "PortfolioUser",
      role: "USER",
    };

    await page.route("**/api/v1/auth/csrf", async (route) => {
      await route.fulfill({
        status: 204,
        headers: {
          "Set-Cookie": "XSRF-TOKEN=e2e-csrf-token; Path=/; SameSite=Lax",
        },
      });
    });

    await page.route("**/api/v1/auth/register", async (route) => {
      await route.fulfill({
        status: 201,
        contentType: "application/json",
        body: JSON.stringify(profile),
      });
    });

    await page.route("**/api/v1/auth/login", async (route) => {
      loggedIn = true;
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        headers: {
          "Set-Cookie": "XSRF-TOKEN=e2e-csrf-token; Path=/; SameSite=Lax",
        },
        body: JSON.stringify(profile),
      });
    });

    await page.route("**/api/v1/auth/refresh", async (route) => {
      if (!loggedIn) {
        await route.fulfill({ status: 401 });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify(profile),
      });
    });

    await page.route("**/api/v1/auth/logout", async (route) => {
      loggedIn = false;
      await route.fulfill({ status: 204 });
    });

    await page.route("**/api/v1/users/me", async (route) => {
      if (!loggedIn) {
        await route.fulfill({
          status: 401,
          contentType: "application/json",
          body: JSON.stringify({ code: "UNAUTHORIZED", message: "Authentication required" }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify(profile),
      });
    });

    await page.route("**/api/v1/movies/collections/**", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ items: [], page: 1, size: 0, totalItems: 0, totalPages: 0 }),
      });
    });

    // 1. Anonymous visit to /account redirects to /login?next=/account
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/account");
    await expect(page).toHaveURL(/\/login\?next=(%2F|\/)account/);

    // 2. Register flow
    await page.goto("/register");
    await page.getByLabel("Display name").fill("PortfolioUser");
    await page.getByLabel("Email address").fill("portfolio.user@example.com");
    await page.getByLabel("Password", { exact: true }).fill("StrongPass123!");
    await page.getByLabel("Confirm password").fill("StrongPass123!");

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase7-register.png"),
        fullPage: false,
      });
    }

    await page.getByRole("button", { name: /Create Account/i }).click();
    await expect(page).toHaveURL(/\/login\?registered=1/);
    await expect(page.getByText(/Account created successfully/i)).toBeVisible();

    // 3. Login flow
    await page.getByLabel("Email address").fill("portfolio.user@example.com");
    await page.getByLabel("Password", { exact: true }).fill("StrongPass123!");

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase7-login.png"),
        fullPage: false,
      });
    }

    await page.getByRole("button", { name: /^Sign In$/i }).click();
    await expect(page).toHaveURL(/\/account/);
    await expect(
      page.getByRole("heading", { name: "PortfolioUser", level: 1 })
    ).toBeVisible();
    await expect(page.getByText("portfolio.user@example.com")).toBeVisible();

    if (process.env.SCREENSHOT_DIR) {
      await page.screenshot({
        path: path.join(process.env.SCREENSHOT_DIR, "phase7-account.png"),
        fullPage: false,
      });
    }

    // 4. Reload /account persists authenticated session
    await page.reload();
    await expect(
      page.getByRole("heading", { name: "PortfolioUser", level: 1 })
    ).toBeVisible();
    await expect(page.getByRole("link", { name: "PortfolioUser" })).toBeVisible();

    // 5. Mobile viewport auth-aware drawer + logout
    await page.setViewportSize({ width: 375, height: 812 });
    const mobileOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(mobileOverflow).toBe(false);

    await page.getByRole("button", { name: /navigation menu/i }).click();
    await page
      .getByRole("navigation", { name: "Mobile navigation" })
      .getByRole("button", { name: /Sign Out/i })
      .click();
    await expect(page).toHaveURL(/\/$/);

    await page.goto("/account");
    await expect(page).toHaveURL(/\/login\?next=(%2F|\/)account/);
  });
});
