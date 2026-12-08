import { fireEvent, screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminMoviesClient } from "@/components/admin/AdminMoviesClient";
import {
  ADMIN_ME, apiError, installFetch, json, paged, renderWithAuth, setCsrfCookie, type RecordedCall,
} from "../support/admin-fixtures";

let searchParams = new URLSearchParams();
vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParams,
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}));

const row = (id: string, title: string, status: string, hasPoster: boolean) => ({
  id, title, status, releaseDate: "2026-03-14", hasPoster, updatedAt: "2026-12-02T09:00:00Z",
});
const ROWS = [
  row("11111111-2222-4333-8444-000000000001", "Harbour Lights", "PUBLISHED", true),
  row("11111111-2222-4333-8444-000000000002", "Northern Draft", "DRAFT", false),
  row("11111111-2222-4333-8444-000000000003", "Old Reel", "ARCHIVED", true),
];

describe("AdminMoviesClient (TC-128, FR-031, NFR-006)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    setCsrfCookie();
    searchParams = new URLSearchParams();
  });

  it("renders a captioned table with status badges, poster yes/no and edit links", async () => {
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/movies" ? json(paged(ROWS, 1, 2)) : undefined));
    renderWithAuth(<AdminMoviesClient />);

    const table = await screen.findByRole("table", { name: /Catalogue movies/ });
    expect(within(table).getAllByRole("columnheader").map((h) => h.textContent)).toEqual([
      "Title", "Status", "Release date", "Poster", "Updated",
    ]);
    const draft = screen.getByRole("link", { name: "Northern Draft" }).closest("tr")!;
    expect(within(draft).getByText("Draft")).toBeInTheDocument();
    expect(within(draft).getByText("No")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Harbour Lights" })).toHaveAttribute(
      "href", "/admin/movies/11111111-2222-4333-8444-000000000001"
    );
    expect(within(screen.getByRole("link", { name: "Old Reel" }).closest("tr")!).getByText("Archived")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Add movie" })).toHaveAttribute("href", "/admin/movies/new");
  });

  it("sends q, status and page, and shows the empty state", async () => {
    const calls = installFetch(ADMIN_ME, (c: RecordedCall) =>
      c.path === "/admin/movies" ? json(c.params.get("q") ? paged([]) : paged(ROWS, 1, 2)) : undefined
    );
    renderWithAuth(<AdminMoviesClient />);
    await screen.findByText("Harbour Lights");

    fireEvent.click(screen.getByRole("button", { name: /next/i }));
    await screen.findByText("Harbour Lights");
    expect(calls.filter((c) => c.path === "/admin/movies").at(-1)!.params.get("page")).toBe("2");

    fireEvent.change(screen.getByLabelText("Title"), { target: { value: "  zzz " } });
    fireEvent.change(screen.getByLabelText("Status"), { target: { value: "DRAFT" } });
    fireEvent.click(screen.getByRole("button", { name: "Search" }));

    expect(await screen.findByText("No movies match these filters.")).toBeInTheDocument();
    const last = calls.filter((c) => c.path === "/admin/movies").at(-1)!;
    expect(last.params.get("q")).toBe("zzz");
    expect(last.params.get("status")).toBe("DRAFT");
    expect(last.params.get("page")).toBe("1");
  });

  it("shows an error with Retry, which refetches", async () => {
    let attempts = 0;
    installFetch(ADMIN_ME, (c) => {
      if (c.path !== "/admin/movies") return undefined;
      attempts += 1;
      return attempts === 1 ? apiError(500, "INTERNAL_ERROR", "Something went wrong") : json(paged(ROWS));
    });
    renderWithAuth(<AdminMoviesClient />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong");
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("Harbour Lights")).toBeInTheDocument();
    expect(attempts).toBe(2);
  });

  it("shows a status message after a permanent delete", async () => {
    searchParams = new URLSearchParams("notice=deleted");
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/movies" ? json(paged([])) : undefined));
    renderWithAuth(<AdminMoviesClient />);
    expect(await screen.findByRole("status")).toHaveTextContent("The movie was deleted permanently.");
  });
});
