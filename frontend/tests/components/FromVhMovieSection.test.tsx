import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { HomeDiscoveryClient } from "@/components/movies/HomeDiscoveryClient";
import { SearchClient } from "@/components/movies/SearchClient";

let searchParams = new URLSearchParams();
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  useSearchParams: () => searchParams,
}));

const ENTRY = {
  id: "11111111-2222-4333-8444-555555555555",
  title: "Harbour Lights",
  releaseDate: "2026-03-14",
  posterUrl: "/api/v1/catalogue/images/99999999-2222-4333-8444-555555555555",
};
const tmdbPage = (title: string) => ({
  items: [{ tmdbMovieId: 7, title, overview: "", posterPath: null, backdropPath: null, releaseDate: "2025-01-01", voteAverage: 7, genreIds: [] }],
  page: 1, size: 20, totalItems: 1, totalPages: 1,
});
const ok = (body: unknown) => Promise.resolve(new Response(JSON.stringify(body), { status: 200 }));
const fail = (status = 502) =>
  Promise.resolve(new Response(JSON.stringify({ status, code: "UPSTREAM", message: `Source down ${status}` }), { status }));

type Mode = "ok" | "empty" | "fail";
function stub(catalogue: () => Mode, tmdb: () => "ok" | "fail") {
  const urls: string[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn((input: string | URL) => {
      const url = String(input);
      urls.push(url);
      if (url.includes("/catalogue/movies")) {
        const mode = catalogue();
        return mode === "fail" ? fail(500) : ok({ results: mode === "ok" ? [ENTRY] : [] });
      }
      return tmdb() === "ok" ? ok(tmdbPage("Tmdb Hit")) : fail();
    })
  );
  return urls;
}

const section = () => screen.getByRole("heading", { name: "From VH Movie" }).closest("section")!;

describe("FromVhMovieSection on home and search (TC-133, FR-038, FR-039)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    searchParams = new URLSearchParams();
  });

  it("home: renders the section above the TMDB collections with links to /movies/custom/{id}", async () => {
    stub(() => "ok", () => "ok");
    render(<HomeDiscoveryClient />);
    const link = await screen.findByRole("link", { name: /Harbour Lights, 2026, Added by VH Movie/ });
    expect(link).toHaveAttribute("href", `/movies/custom/${ENTRY.id}`);
    const headings = screen.getAllByRole("heading", { level: 2 }).map((h) => h.textContent);
    expect(headings.indexOf("From VH Movie")).toBeLessThan(headings.indexOf("Trending This Week"));
    // Served directly by the backend, never through /_next/image.
    const src = within(section()).getByRole("img", { name: "Harbour Lights poster" }).getAttribute("src")!;
    expect(new URL(src, "http://localhost").pathname).toBe(ENTRY.posterUrl);
    expect(src).not.toContain("/_next/image");
  });

  it("home: hidden when there are no entries", async () => {
    stub(() => "empty", () => "ok");
    render(<HomeDiscoveryClient />);
    await screen.findAllByText("Tmdb Hit");
    await waitFor(() => expect(screen.queryByRole("heading", { name: "From VH Movie" })).toBeNull());
  });

  it("home: a catalogue error has its own Retry while TMDB content still renders", async () => {
    let attempts = 0;
    stub(() => (++attempts === 1 ? "fail" : "ok"), () => "ok");
    render(<HomeDiscoveryClient />);
    const retry = await screen.findByRole("button", { name: "Retry From VH Movie" });
    expect(screen.getAllByText("Tmdb Hit").length).toBeGreaterThan(0);
    fireEvent.click(retry);
    expect(await screen.findByRole("link", { name: /Harbour Lights/ })).toBeInTheDocument();
  });

  it("home: a TMDB error does not affect the catalogue section", async () => {
    stub(() => "ok", () => "fail");
    render(<HomeDiscoveryClient />);
    expect(await screen.findByRole("link", { name: /Harbour Lights/ })).toBeInTheDocument();
    expect((await screen.findAllByText(/Source down 502/)).length).toBeGreaterThan(0);
    expect(within(section()).queryByRole("alert")).toBeNull();
  });

  it("search: sends query, year and limit=10 and shows the block above TMDB results", async () => {
    searchParams = new URLSearchParams("query=harbour&year=2026");
    const urls = stub(() => "ok", () => "ok");
    render(<SearchClient />);
    expect(await screen.findByRole("link", { name: /Harbour Lights/ })).toHaveAttribute("href", `/movies/custom/${ENTRY.id}`);
    await screen.findByText("Tmdb Hit");
    const catalogueUrl = new URL(urls.find((u) => u.includes("/catalogue/movies"))!, "http://x");
    expect(catalogueUrl.searchParams.get("query")).toBe("harbour");
    expect(catalogueUrl.searchParams.get("year")).toBe("2026");
    expect(catalogueUrl.searchParams.get("limit")).toBe("10");
    const block = section();
    const tmdbCard = screen.getByText("Tmdb Hit");
    expect(block.compareDocumentPosition(tmdbCard) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it("search: hidden when nothing matches; errors are independent of TMDB", async () => {
    searchParams = new URLSearchParams("query=zzz");
    stub(() => "empty", () => "fail");
    const { unmount } = render(<SearchClient />);
    expect(await screen.findByText("Search failed")).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "From VH Movie" })).toBeNull();
    unmount();

    stub(() => "fail", () => "ok");
    render(<SearchClient />);
    expect(await screen.findByText("Tmdb Hit")).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Retry From VH Movie" })).toBeInTheDocument();
    expect(screen.queryByText("Search failed")).toBeNull();
  });
});
