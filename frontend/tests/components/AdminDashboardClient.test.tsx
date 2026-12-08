import { fireEvent, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminDashboardClient } from "@/components/admin/AdminDashboardClient";
import { ADMIN_ME, adminCalls, apiError, installFetch, json, renderWithAuth } from "../support/admin-fixtures";

const SUMMARY = {
  totalUsers: 1204, activeUsers: 1190, suspendedUsers: 14, adminUsers: 2,
  totalReviews: 530, visibleReviews: 521, hiddenReviews: 9,
  watchlistItems: 3100, usersWithWatchlistItems: 640,
  publishedMovies: 12, draftMovies: 3, archivedMovies: 1, generatedAt: "2026-12-08T10:00:00Z",
};

describe("AdminDashboardClient (TC-093, FR-018)", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("shows a skeleton while pending", () => {
    installFetch(ADMIN_ME, () => new Promise<never>(() => {}));
    renderWithAuth(<AdminDashboardClient />);
    expect(screen.getByLabelText("Loading")).toHaveAttribute("aria-busy", "true");
  });

  it("shows twelve labelled counts, including the three movie counts (TC-135), and generatedAt", async () => {
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/dashboard/summary" ? json(SUMMARY) : undefined));
    renderWithAuth(<AdminDashboardClient />);
    expect(await screen.findByText("1,204")).toBeInTheDocument();
    const expected: Array<[string, string]> = [
      ["Total users", "1,204"], ["Active users", "1,190"], ["Suspended users", "14"], ["Administrators", "2"],
      ["Total reviews", "530"], ["Visible reviews", "521"], ["Hidden reviews", "9"],
      ["Watchlist items", "3,100"], ["Users with a watchlist", "640"],
      ["Published movies", "12"], ["Draft movies", "3"], ["Archived movies", "1"],
    ];
    const terms = screen.getAllByRole("term");
    expect(terms).toHaveLength(12);
    for (const [label, value] of expected) {
      const term = screen.getByText(label, { selector: "dt" });
      expect(term.nextElementSibling).toHaveTextContent(value);
    }
    expect(document.querySelector("time")).toHaveAttribute("dateTime", "2026-12-08T10:00:00Z");
  });

  it("shows an error with Retry, which refetches", async () => {
    let attempts = 0;
    const calls = installFetch(ADMIN_ME, (c) => {
      if (c.path !== "/admin/dashboard/summary") return undefined;
      attempts += 1;
      return attempts === 1 ? apiError(500, "INTERNAL_ERROR", "An unexpected error occurred") : json(SUMMARY);
    });
    renderWithAuth(<AdminDashboardClient />);
    expect(await screen.findByRole("alert")).toHaveTextContent("An unexpected error occurred");
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("1,204")).toBeInTheDocument();
    expect(adminCalls(calls)).toHaveLength(2);
  });

  it("shows a dash for a count the server did not send instead of failing the page", async () => {
    const { publishedMovies: _omit, ...older } = SUMMARY;
    void _omit;
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/dashboard/summary" ? json(older) : undefined));
    renderWithAuth(<AdminDashboardClient />);
    expect(await screen.findByText("1,204")).toBeInTheDocument();
    expect(screen.getByText("Published movies", { selector: "dt" }).nextElementSibling).toHaveTextContent("—");
  });
});
