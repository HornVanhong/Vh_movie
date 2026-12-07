import { expect, test } from "@playwright/test";

test.describe("Live Next.js /api/v1 Proxy E2E against Spring Boot + PostgreSQL 16 (TC-004)", () => {
  test("forwards cookies, Set-Cookie headers, and X-CSRF-TOKEN across full user lifecycle", async ({
    page,
    context,
  }) => {
    const uniqueEmail = `tc004.${Date.now()}@example.com`;
    const displayName = "ProxyVerifier";
    const password = "StrongPassword123!";

    // 1. Live health check via Next.js proxy
    const healthRes = await page.request.get("/api/v1/health");
    expect(healthRes.status()).toBe(200);
    expect(await healthRes.json()).toMatchObject({ status: "UP" });

    // 2. Register via UI -> Next.js proxy -> Spring Boot -> PostgreSQL 16
    await page.goto("/register");
    await page.getByLabel("Display name").fill(displayName);
    await page.getByLabel("Email address").fill(uniqueEmail);
    await page.getByLabel("Password", { exact: true }).fill(password);
    await page.getByLabel("Confirm password").fill(password);
    await page.getByRole("button", { name: /Create Account/i }).click();

    await expect(page).toHaveURL(/\/login\?registered=1/);

    // 3. Login via UI -> verify multiple Set-Cookie headers arrive intact on Chromium
    await page.getByLabel("Email address").fill(uniqueEmail);
    await page.getByLabel("Password", { exact: true }).fill(password);
    await page.getByRole("button", { name: /^Sign In$/i }).click();

    await expect(page).toHaveURL(/\/account$/);
    await expect(page.getByRole("heading", { name: displayName })).toBeVisible();
    await expect(page.getByText(uniqueEmail)).toBeVisible();

    const cookiesAfterLogin = await context.cookies();
    const accessCookie = cookiesAfterLogin.find((c) => c.name === "access_token");
    const refreshCookie = cookiesAfterLogin.find((c) => c.name === "refresh_token");
    const xsrfCookie = cookiesAfterLogin.find((c) => c.name === "XSRF-TOKEN");

    expect(accessCookie).toBeDefined();
    expect(accessCookie?.httpOnly).toBe(true);
    expect(accessCookie?.sameSite).toBe("Lax");
    expect(accessCookie?.path).toBe("/api/v1");

    expect(refreshCookie).toBeDefined();
    expect(refreshCookie?.httpOnly).toBe(true);
    expect(refreshCookie?.sameSite).toBe("Lax");
    expect(refreshCookie?.path).toBe("/api/v1/auth");

    expect(xsrfCookie).toBeDefined();
    expect(xsrfCookie?.httpOnly).toBe(false);

    const initialRefreshVal = refreshCookie!.value;

    // 4. Persist session across hard browser reload
    await page.reload();
    await expect(page.getByRole("heading", { name: displayName })).toBeVisible();

    // 5. Missing X-CSRF-TOKEN on mutation must still be rejected with 403 by Spring Boot
    const csrfMissingStatus = await page.evaluate(async () => {
      const res = await fetch("/api/v1/users/me/watchlist", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ tmdbMovieId: 550 }),
        credentials: "include",
      });
      return res.status;
    });
    expect(csrfMissingStatus).toBe(403);

    // 6. Real Watchlist + Review CRUD on /movies/550 through live Next.js proxy
    await page.goto("/movies/550");
    await expect(page.getByRole("heading", { name: "Fight Club", level: 1 })).toBeVisible();

    await page.getByRole("button", { name: /Add Fight Club to watchlist/i }).click();
    await expect(
      page.getByRole("button", { name: /Remove Fight Club from watchlist/i })
    ).toBeVisible();

    await page.goto("/watchlist");
    await expect(page.getByText("Fight Club")).toBeVisible();
    await page.getByRole("button", { name: /Remove Fight Club from watchlist/i }).click();
    await expect(page.getByRole("heading", { name: "Your watchlist is empty" })).toBeVisible();

    await page.goto("/movies/550");
    await page.getByRole("radio", { name: "5 stars" }).click();
    await page.getByLabel(/Review notes/i).fill("Verified live proxy E2E review.");
    await page.getByRole("button", { name: /Submit Review/i }).click();
    await expect(page.getByText("Verified live proxy E2E review.")).toBeVisible();
    await expect(page.getByText("5.0 / 5")).toBeVisible();

    await page.getByRole("button", { name: /^Edit$/i }).click();
    await page.getByRole("radio", { name: "4 stars" }).click();
    await page.getByLabel("Edit review notes").fill("Updated via live Next.js proxy.");
    await page.getByRole("button", { name: /Save Changes/i }).click();
    await expect(page.getByText("Updated via live Next.js proxy.")).toBeVisible();
    await expect(page.getByText("4.0 / 5")).toBeVisible();

    await page.getByRole("button", { name: /^Delete$/i }).click();
    await page.getByRole("button", { name: /Confirm Delete/i }).click();
    await expect(page.getByText("Updated via live Next.js proxy.")).toHaveCount(0);

    // 7. Refresh rotation through Next.js proxy updates refresh_token cookie
    const refreshStatus = await page.evaluate(async () => {
      const xsrf = document.cookie
        .split("; ")
        .find((row) => row.startsWith("XSRF-TOKEN="))
        ?.split("=")
        .slice(1)
        .join("=");
      const res = await fetch("/api/v1/auth/refresh", {
        method: "POST",
        headers: xsrf ? { "X-CSRF-TOKEN": decodeURIComponent(xsrf) } : {},
        credentials: "include",
      });
      return res.status;
    });
    expect(refreshStatus).toBe(200);

    const rotatedCookies = await context.cookies();
    const rotatedRefresh = rotatedCookies.find((c) => c.name === "refresh_token");
    expect(rotatedRefresh?.value).toBeTruthy();
    expect(rotatedRefresh?.value).not.toBe(initialRefreshVal);

    // 8. Logout clears cookies & redirects /account back to /login
    await page.getByRole("button", { name: "Sign out" }).click();
    await expect(page).toHaveURL(/\/$/);

    await page.goto("/account");
    await expect(page).toHaveURL(/\/login\?next=%2Faccount|\/login\?next=\/account/);
  });
});
