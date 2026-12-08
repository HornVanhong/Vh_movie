import { expect, test, type Page } from "@playwright/test";
import { horizontalOverflow, mockAdminApi, publishedMovie } from "./admin-mocks";

const ADMIN_PAGES = ["/admin", "/admin/users", "/admin/reviews", "/admin/audit-log"];
const VIEWPORTS = [
  { width: 375, height: 812 },
  { width: 768, height: 1024 },
  { width: 1280, height: 800 },
];

async function waitForPage(page: Page) {
  await expect(page.locator("main h1").first()).toBeVisible();
  await expect(page.locator("[aria-busy=true]")).toHaveCount(0);
}

/** Pixels by which the primary nav's last link runs under the right-hand header cluster (LESSONS_LEARNED F-1). */
const navOverlap = (page: Page) =>
  page.evaluate(() => {
    const links = document.querySelectorAll('nav[aria-label="Primary navigation"] a');
    const cluster = document.querySelector("header > div")!.children[1];
    return links[links.length - 1].getBoundingClientRect().right - cluster.getBoundingClientRect().left;
  });

/** Tabs through the page and returns elements that showed neither an outline nor a ring. */
async function elementsWithoutFocusIndicator(page: Page, maxTabs = 80): Promise<string[]> {
  await page.locator("body").click({ position: { x: 1, y: 1 } });
  const missing: string[] = [];
  const seen = new Set<string>();
  for (let i = 0; i < maxTabs; i++) {
    await page.keyboard.press("Tab");
    await page.waitForTimeout(20); // let transitions settle
    const info = await page.evaluate(() => {
      const el = document.activeElement as HTMLElement | null;
      if (!el || el === document.body || el.hasAttribute("data-focus-guard")) return null;
      const style = getComputedStyle(el);
      const outline = style.outlineStyle !== "none" && parseFloat(style.outlineWidth) > 0;
      const ring = style.boxShadow !== "none";
      const label = `${el.tagName.toLowerCase()}:${(el.getAttribute("aria-label") ?? el.textContent ?? "").trim().slice(0, 40)}`;
      return { label, visible: outline || ring };
    });
    if (!info) continue;
    if (seen.has(info.label)) break; // wrapped around
    seen.add(info.label);
    if (!info.visible) missing.push(info.label);
  }
  return missing;
}

test("TC-101: admin pages and /help fit 375/768/1280 without horizontal overflow", async ({ page }) => {
  test.setTimeout(120_000);
  const state = await mockAdminApi(page, "ADMIN");
  for (const viewport of VIEWPORTS) {
    await page.setViewportSize(viewport);
    for (const route of ADMIN_PAGES) {
      await page.goto(route);
      await waitForPage(page);
      expect(await horizontalOverflow(page), `${route} @ ${viewport.width}px`).toBeLessThanOrEqual(0);
    }
  }
  state.role = null;
  for (const viewport of VIEWPORTS) {
    await page.setViewportSize(viewport);
    await page.goto("/help");
    await expect(page.getByRole("heading", { level: 1, name: "Help" })).toBeVisible();
    expect(await horizontalOverflow(page), `/help @ ${viewport.width}px`).toBeLessThanOrEqual(0);
  }
});

test("TC-101 (owner request): signed in as ADMIN with the Admin link visible, no overflow at any width 768–1023px", async ({ page }) => {
  test.setTimeout(180_000);
  await mockAdminApi(page, "ADMIN");
  for (const route of ["/", "/admin", "/admin/users"]) {
    await page.setViewportSize({ width: 768, height: 1024 });
    await page.goto(route);
    const adminLink = page.locator("header").getByRole("link", { name: "Admin", exact: true });
    await expect(adminLink).toBeVisible();
    for (let width = 768; width <= 1023; width++) {
      await page.setViewportSize({ width, height: 1024 });
      expect(await horizontalOverflow(page), `${route} @ ${width}px`).toBeLessThanOrEqual(0);
      const box = await page.locator("header").getByRole("button", { name: "Sign out" }).boundingBox();
      expect(box && box.x + box.width, `Sign out inside viewport ${route} @ ${width}px`).toBeLessThanOrEqual(width);
      expect(await navOverlap(page), `primary nav overlaps the right cluster ${route} @ ${width}px`).toBeLessThanOrEqual(0);
    }
    // Quick search widens on focus (LESSONS_LEARNED F-1): re-check with it focused.
    for (let width = 768; width <= 1023; width += 15) {
      await page.setViewportSize({ width, height: 1024 });
      await page.getByRole("textbox", { name: "Quick search movies" }).focus();
      await page.waitForTimeout(200);
      expect(await horizontalOverflow(page), `${route} @ ${width}px, search focused`).toBeLessThanOrEqual(0);
      expect(await navOverlap(page), `nav overlap ${route} @ ${width}px, search focused`).toBeLessThanOrEqual(0);
    }
  }
});

test("TC-101: every focusable element on the admin pages and /help shows a visible focus indicator", async ({ page }) => {
  test.setTimeout(120_000);
  const state = await mockAdminApi(page, "ADMIN");
  await page.setViewportSize({ width: 1280, height: 900 });
  for (const route of ADMIN_PAGES) {
    await page.goto(route);
    await waitForPage(page);
    expect(await elementsWithoutFocusIndicator(page), route).toEqual([]);
  }
  state.role = null;
  await page.goto("/help");
  await expect(page.getByRole("heading", { level: 1, name: "Help" })).toBeVisible();
  expect(await elementsWithoutFocusIndicator(page), "/help").toEqual([]);
});

test("TC-137: movie admin pages and the catalogue detail page fit 375/768/1280 and show focus indicators", async ({ page }) => {
  test.setTimeout(180_000);
  const state = await mockAdminApi(page, "ADMIN");
  const entry = publishedMovie("A Very Long Catalogue Title That Should Wrap Rather Than Overflow On Phones", {
    backdrop: { url: "/api/v1/catalogue/images/00000000-0000-4000-8000-0000000000ff", contentType: "image/jpeg", width: 1280, height: 720, byteSize: 1000, credit: "Harbour Films" },
  });
  state.movies.push(entry);
  const routes = ["/admin/movies", "/admin/movies/new", `/admin/movies/${entry.id}`, `/movies/custom/${entry.id}`];
  for (const viewport of VIEWPORTS) {
    await page.setViewportSize(viewport);
    for (const route of routes) {
      await page.goto(route);
      await waitForPage(page);
      expect(await horizontalOverflow(page), `${route} @ ${viewport.width}px`).toBeLessThanOrEqual(0);
    }
  }
  // The list table scrolls inside its own region at 375px.
  await page.setViewportSize(VIEWPORTS[0]);
  await page.goto("/admin/movies");
  await waitForPage(page);
  const region = page.getByRole("region", { name: /Catalogue movies/ });
  expect(await region.evaluate((el) => el.scrollWidth > el.clientWidth)).toBe(true);

  await page.setViewportSize({ width: 1280, height: 900 });
  for (const route of routes) {
    await page.goto(route);
    await waitForPage(page);
    expect(await elementsWithoutFocusIndicator(page, 120), route).toEqual([]);
  }
});
