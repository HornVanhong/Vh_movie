// NFR-004 agent pre-check (post BUG-001..007): 8 routes x 3 viewports x signed-out/signed-in. Mocked /api/v1 (same approach as tests/e2e).
const path = require("path");
const fs = require("fs");
const { chromium } = require(path.resolve(__dirname, "../../../../frontend/node_modules/@playwright/test"));

const BASE = "http://127.0.0.1:3000";
const OUT = process.argv[2] || __dirname;
fs.mkdirSync(OUT, { recursive: true });

const VIEWPORTS = [
  { name: "375", width: 375, height: 812 },
  { name: "768", width: 768, height: 1024 },
  { name: "1280", width: 1280, height: 800 },
];
const ROUTES = [
  { path: "/" },
  { path: "/discover" },
  { path: "/search?query=fight" },
  { path: "/movies/550" },
  { path: "/login" },
  { path: "/register" },
  { path: "/watchlist" },
  { path: "/account" },
];

const movie = (id, title) => ({ tmdbMovieId: id, title, overview: "Synthetic overview.", posterPath: null, backdropPath: null, releaseDate: "1999-10-15", voteAverage: 8.1, genreIds: [18] });
const paged = (items) => ({ items, page: 1, size: items.length, totalItems: items.length, totalPages: 1 });
const MOVIES = [movie(550, "Fight Club"), movie(680, "Pulp Fiction"), movie(13, "Forrest Gump"), movie(155, "The Dark Knight")];
const USER = { id: "u-me", email: "audit.user@example.com", displayName: "AuditUser", role: "USER" };

async function mock(page, auth) {
  await page.route("**/api/v1/**", async (route) => {
    const u = new URL(route.request().url());
    const p = u.pathname.replace("/api/v1", "");
    const json = (b, s = 200) => route.fulfill({ status: s, contentType: "application/json", body: JSON.stringify(b) });
    if (p === "/auth/csrf") return route.fulfill({ status: 204, headers: { "Set-Cookie": "XSRF-TOKEN=t; Path=/; SameSite=Lax" } });
    if (p === "/auth/refresh") return route.fulfill({ status: auth ? 200 : 401 });
    if (p === "/users/me") return auth ? json(USER) : route.fulfill({ status: 401 });
    if (p.startsWith("/movies/collections/")) return json(paged(MOVIES));
    if (p === "/movies/genres") return json([{ id: 18, name: "Drama" }, { id: 28, name: "Action" }, { id: 35, name: "Comedy" }]);
    if (p === "/movies/search" || p === "/movies/discover") return json(paged(MOVIES));
    if (p === "/movies/550/reviews") return json({ averageRating: 4, reviewCount: 1, reviews: { items: [{ id: "r1", tmdbMovieId: 550, authorDisplayName: "CriticOne", rating: 4, content: "Bold.", createdAt: "2026-12-07T10:00:00Z", updatedAt: "2026-12-07T10:00:00Z", isOwner: false }], page: 1, size: 10, totalItems: 1, totalPages: 1 } });
    if (p === "/movies/550") return json({ tmdbMovieId: 550, title: "Fight Club", tagline: "Mischief. Mayhem. Soap.", overview: "An insomniac office worker forms an underground fight club.", posterPath: null, backdropPath: null, releaseDate: "1999-10-15", runtimeMinutes: 139, voteAverage: 8.4, voteCount: 29000, genres: [{ id: 18, name: "Drama" }], cast: [{ id: 819, name: "Edward Norton", character: "The Narrator", profilePath: null }], videos: [{ id: "v1", name: "Official Trailer", site: "YouTube", key: "SUXWAEX2jlg", type: "Trailer", official: true }] });
    if (p === "/users/me/watchlist/550/status") return json({ tmdbMovieId: 550, inWatchlist: false });
    if (p === "/users/me/watchlist" && route.request().method() === "POST") return json({ id: "w1", tmdbMovieId: 550, movieTitle: "Fight Club", posterPath: null, releaseYear: 1999, createdAt: "2026-12-07T10:00:00Z" }, 201);
    if (p === "/users/me/watchlist") return json(paged([{ id: "w1", tmdbMovieId: 550, movieTitle: "Fight Club", posterPath: null, releaseYear: 1999, createdAt: "2026-12-07T10:00:00Z" }]));
    return route.fulfill({ status: 404, contentType: "application/json", body: "{}" });
  });
  // Block external images/iframes so results do not depend on network.
  await page.route(/^https:\/\/(image\.tmdb\.org|www\.youtube-nocookie\.com)\//, (r) => r.abort());
}

// In-page probes ------------------------------------------------------------
const PROBE_STATIC = () => {
  const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el); return r.width > 0 && r.height > 0 && cs.visibility !== "hidden" && cs.display !== "none"; };
  const name = (el) => {
    if (el.getAttribute("aria-label")) return el.getAttribute("aria-label").trim();
    const lb = el.getAttribute("aria-labelledby");
    if (lb) return lb.split(/\s+/).map((id) => document.getElementById(id)?.textContent || "").join(" ").trim();
    if (el.labels && el.labels.length) return [...el.labels].map((l) => l.textContent).join(" ").trim();
    const t = (el.innerText || el.textContent || "").trim(); if (t) return t;
    const img = el.querySelector("img[alt]"); if (img && img.alt.trim()) return img.alt.trim();
    return (el.getAttribute("title") || el.getAttribute("placeholder") || "").trim();
  };
  const sel = "a[href],button,input:not([type=hidden]),select,textarea,[tabindex]:not([tabindex='-1']),[role=button],[role=link],[role=radio]";
  const els = [...document.querySelectorAll(sel)].filter(vis);
  const unnamed = els.filter((e) => !name(e)).map((e) => e.outerHTML.slice(0, 140));
  const fields = [...document.querySelectorAll("input:not([type=hidden]),select,textarea")].filter(vis);
  const unlabeled = fields.filter((f) => !(f.labels && f.labels.length) && !f.getAttribute("aria-label") && !f.getAttribute("aria-labelledby")).map((e) => e.outerHTML.slice(0, 140));
  const footer = document.querySelector("footer");
  return {
    interactiveCount: els.length,
    unnamed, unlabeledFields: unlabeled, fieldCount: fields.length,
    overflowPx: Math.max(0, document.documentElement.scrollWidth - window.innerWidth),
    attribution: !!footer && /uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB/i.test(footer.innerText),
    endorsementClaim: /(endorsed|certified|approved|partnered|official)\s+(by|with)\s+TMDB/i.test(document.body.innerText.replace(/not endorsed, certified, or otherwise approved by TMDB/gi, "")),
    h1: [...document.querySelectorAll("h1")].map((h) => h.textContent.trim()),
    headerRightEdge: Math.max(0, ...[...document.querySelectorAll("header *")].filter(vis).map((e) => Math.round(e.getBoundingClientRect().right))),
    headerSignOut: (() => { const b = document.querySelector("header button[aria-label='Sign out']"); if (!b || !vis(b)) return null; const r = b.getBoundingClientRect(); return { right: Math.round(r.right), height: Math.round(r.height), text: b.innerText.trim() }; })(),
    tmdbLogo: (() => { const i = footer?.querySelector("img[alt*='TMDB']"); return i ? { alt: i.alt, src: i.getAttribute("src"), height: Math.round(i.getBoundingClientRect().height), loaded: i.complete && i.naturalWidth > 0 } : null; })(),
    lang: document.documentElement.lang,
  };
};

const PROBE_FOCUS = () => {
  const el = document.activeElement;
  if (!el || el === document.body) return null;
  const cs = getComputedStyle(el);
  const ring = (cs.outlineStyle !== "none" && parseFloat(cs.outlineWidth) > 0) || (cs.boxShadow && cs.boxShadow !== "none");
  const r = el.getBoundingClientRect();
  const label = (el.getAttribute("aria-label") || (el.labels && el.labels[0]?.textContent) || el.innerText || el.getAttribute("placeholder") || "").trim().replace(/\s+/g, " ").slice(0, 50);
  return { tag: el.tagName.toLowerCase(), role: el.getAttribute("role"), label, focusVisible: el.matches(":focus-visible"), indicator: !!ring, inViewport: r.bottom > 0 && r.top < window.innerHeight && r.right > 0 && r.left < window.innerWidth, outline: `${cs.outlineStyle} ${cs.outlineWidth}`, boxShadow: cs.boxShadow === "none" ? "none" : "ring" };
};

async function tabWalk(page, max = 80) {
  await page.evaluate(() => { document.activeElement?.blur(); window.scrollTo(0, 0); });
  await page.locator("body").focus().catch(() => {});
  const stops = []; const seen = new Set(); let bodyHits = 0;
  for (let i = 0; i < max; i++) {
    await page.keyboard.press("Tab");
    await page.waitForTimeout(40);
    const f = await page.evaluate(PROBE_FOCUS);
    if (!f) { if (stops.length && ++bodyHits >= 2) break; continue; }
    const key = `${f.tag}|${f.role}|${f.label}`;
    if (seen.has(key) && stops.length > 3 && key === `${stops[0].tag}|${stops[0].role}|${stops[0].label}`) break; // wrapped
    seen.add(key); stops.push(f);
  }
  return stops;
}

async function scenarios(page, route, vp) {
  const r = {};
  const kb = page.keyboard;
  const focusedName = () => page.evaluate(() => (document.activeElement?.getAttribute("aria-label") || document.activeElement?.innerText || "").trim());
  try {
    if (vp.name === "375") {
      const t = page.getByRole("button", { name: /navigation menu/i });
      await t.focus(); await kb.press("Enter");
      r.mobileMenuOpensByKeyboard = await page.getByRole("navigation", { name: "Mobile navigation" }).isVisible();
      r.mobileMenuAriaExpanded = await t.getAttribute("aria-expanded");
      await kb.press("Escape"); await page.waitForTimeout(150);
      r.mobileMenuClosesOnEscape = !(await page.getByRole("navigation", { name: "Mobile navigation" }).isVisible().catch(() => false));
      if (!r.mobileMenuClosesOnEscape) { await t.focus(); await kb.press("Enter"); }
    }
    if (route.path === "/movies/550") {
      r.cardOrPosterNamesWithPlaceholder = await page.evaluate(() => [...document.querySelectorAll("a")].filter((a) => /No Poster/.test(a.getAttribute("aria-label") || a.innerText)).length);
      const trig = page.getByRole("button", { name: /trailer/i }).first();
      await trig.focus(); await kb.press("Enter");
      const dlg = page.getByRole("dialog");
      r.trailerOpensByKeyboard = await dlg.isVisible();
      r.trailerFocusMovedIntoDialog = await page.evaluate(() => !!document.activeElement?.closest("[role=dialog]"));
      const inside = [];
      for (let i = 0; i < 6; i++) { await kb.press("Tab"); inside.push(await page.evaluate(() => !!document.activeElement?.closest("[role=dialog]"))); }
      r.trailerFocusTrapped = inside.every(Boolean);
      await kb.press("Escape"); await page.waitForTimeout(150);
      r.trailerClosesOnEscape = !(await dlg.isVisible().catch(() => false));
      r.trailerFocusReturnedTo = await focusedName();
      const wb = page.getByRole("button", { name: /watchlist/i }).first();
      await wb.focus(); r.watchlistBefore = { label: await wb.getAttribute("aria-label"), pressed: await wb.getAttribute("aria-pressed") };
      await kb.press("Enter"); await page.waitForTimeout(600);
      r.watchlistAfterEnter = { label: await wb.getAttribute("aria-label"), pressed: await wb.getAttribute("aria-pressed") };
      const star = page.getByRole("radio", { name: "4 stars" });
      if (await star.count()) {
        await star.focus(); await kb.press("Space");
        r.starSpaceSelects4 = (await star.getAttribute("aria-checked")) === "true";
        await kb.press("ArrowRight");
        r.starArrowKeyMoves = (await focusedName()) === "5 stars";
        await page.getByRole("radio", { name: "1 star" }).focus();
        let tabs = 0; for (; tabs < 6; tabs++) { await kb.press("Tab"); if (!/^\d stars?$/.test(await focusedName())) break; }
        r.starTabStopsInGroup = tabs + 1;
        r.starTabbableCount = await page.evaluate(() => [...document.querySelectorAll("[role=radiogroup] [role=radio]")].filter((b) => b.tabIndex === 0).length);
      } else r.starPicker = "not rendered";
    }
    if (page.url().endsWith("/login") || page.url().endsWith("/register")) {
      const submit = page.locator("main form button[type=submit], main form button:not([type])").first();
      await submit.focus(); await kb.press("Enter"); await page.waitForTimeout(300);
      r.emptySubmitErrors = await page.evaluate(() => {
        const inv = [...document.querySelectorAll("main [aria-invalid=true]")];
        const described = inv.filter((e) => e.getAttribute("aria-describedby") && document.getElementById(e.getAttribute("aria-describedby").split(" ")[0]));
        const alerts = [...document.querySelectorAll("main [role=alert], main [aria-live]")].map((a) => a.textContent.trim()).filter(Boolean);
        const native = [...document.querySelectorAll("main input")].filter((i) => !i.checkValidity()).length;
        return { ariaInvalid: inv.length, describedBy: described.length, alerts, nativeInvalid: native, focusOn: document.activeElement?.getAttribute("name") || document.activeElement?.id || document.activeElement?.tagName };
      });
    }
    if (route.path === "/discover") {
      const chip = page.getByRole("button", { name: /^Action$/ });
      if (await chip.count()) { await chip.focus(); await kb.press("Enter"); await page.waitForTimeout(300); r.genreChipPressed = await chip.getAttribute("aria-pressed"); }
      r.selects = await page.evaluate(() => [...document.querySelectorAll("main select")].map((s) => (s.labels?.[0]?.textContent || s.getAttribute("aria-label") || "").trim()));
    }
  } catch (e) { r.error = String(e).slice(0, 200); }
  return r;
}

(async () => {
  const browser = await chromium.launch();
  const results = [];
  for (const route of ROUTES) {
   for (const auth of [false, true]) {
    for (const vp of VIEWPORTS) {
      const ctx = await browser.newContext({ viewport: { width: vp.width, height: vp.height } });
      const page = await ctx.newPage();
      const errors = []; page.on("pageerror", (e) => errors.push(String(e).slice(0, 160)));
      await mock(page, auth);
      await page.goto(BASE + route.path, { waitUntil: "networkidle" });
      if (route.setup) await route.setup(page);
      await page.waitForTimeout(400);
      const stat = await page.evaluate(PROBE_STATIC);
      const slug = route.path === "/" ? "home" : route.path.slice(1).split("?")[0].replace(/\//g, "-");
      const shot = `${slug}-${vp.name}-${auth ? "signedin" : "signedout"}.jpg`;
      await page.screenshot({ path: path.join(OUT, shot), type: "jpeg", quality: 55, fullPage: true });
      const stops = await tabWalk(page);
      await page.goto(BASE + route.path, { waitUntil: "networkidle" });
      if (route.setup) await route.setup(page);
      const sc = await scenarios(page, route, vp);
      results.push({ route: route.path, auth, viewport: vp.name, finalUrl: page.url().replace(BASE, ""), screenshot: shot, ...stat, tabStops: stops.length, stopsWithoutIndicator: stops.filter((s) => !s.indicator).map((s) => `${s.tag}:${s.label}`), stopsNotFocusVisible: stops.filter((s) => !s.focusVisible).length, scenarios: sc, pageErrors: errors });
      await ctx.close();
      process.stdout.write(".");
    }
   }
  }
  // Anonymous access to protected routes
  for (const p of ["/watchlist", "/account"]) {
    const ctx = await browser.newContext(); const page = await ctx.newPage(); await mock(page, false);
    await page.goto(BASE + p, { waitUntil: "networkidle" }); await page.waitForTimeout(500);
    results.push({ route: p, auth: false, check: "anonymous redirect", finalUrl: page.url().replace(BASE, "") });
    await ctx.close();
  }
  await browser.close();
  fs.writeFileSync(path.join(OUT, "results.json"), JSON.stringify(results, null, 2));
  console.log("\ndone", results.length);
})();
