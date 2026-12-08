import { fireEvent, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { CatalogueMovieDetailClient } from "@/components/movies/CatalogueMovieDetailClient";
import { MOVIE_ID, apiError, installFetch, json, renderWithAuth, type RecordedCall } from "../support/admin-fixtures";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}));

const EMPTY_REVIEWS = { averageRating: null, reviewCount: 0, reviews: { items: [], page: 1, size: 10, totalItems: 0, totalPages: 0 } };
const FULL = {
  id: MOVIE_ID,
  title: "The Quiet Harbour",
  overview: "<script>alert('x')</script> A keeper's last winter.",
  releaseDate: "2026-03-14",
  runtimeMinutes: 104,
  genres: ["DRAMA", "SCIENCE_FICTION"],
  trailerYoutubeKey: "dQw4w9WgXcQ",
  posterUrl: "/api/v1/catalogue/images/aaaaaaaa-2222-4333-8444-555555555555",
  posterCredit: "Studio North",
  backdropUrl: "/api/v1/catalogue/images/bbbbbbbb-2222-4333-8444-555555555555",
  backdropCredit: "Harbour Films",
  publishedAt: "2026-12-01T09:00:00Z",
};
const MINIMAL = {
  ...FULL, overview: null, releaseDate: null, runtimeMinutes: null, genres: [], trailerYoutubeKey: null,
  posterUrl: null, posterCredit: null, backdropUrl: null, backdropCredit: null,
};

function serve(detail: object | Response) {
  return installFetch(null, (c: RecordedCall) => {
    if (c.path === `/catalogue/movies/${MOVIE_ID}/reviews`) return json(EMPTY_REVIEWS);
    if (c.path === `/catalogue/movies/${MOVIE_ID}`) return detail instanceof Response ? detail : json(detail);
    return undefined;
  });
}

describe("CatalogueMovieDetailClient (TC-132, FR-037)", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("renders the badge, credits, genres and escaped overview; the trailer opens the youtube-nocookie modal", async () => {
    const calls = serve(FULL);
    renderWithAuth(<CatalogueMovieDetailClient rawId={MOVIE_ID} />);

    expect(await screen.findByRole("heading", { level: 1, name: "The Quiet Harbour" })).toBeInTheDocument();
    expect(screen.getByText("Added by VH Movie")).toBeInTheDocument();
    expect(screen.getByText("Poster: Studio North")).toBeInTheDocument();
    expect(screen.getByText("Backdrop: Harbour Films")).toBeInTheDocument();
    expect(screen.getByText("Science Fiction")).toBeInTheDocument();
    expect(screen.getByText("1h 44m")).toBeInTheDocument();
    // Overview is text, never markup.
    expect(screen.getByText(/<script>alert\('x'\)<\/script> A keeper's last winter\./)).toBeInTheDocument();
    expect(document.querySelector("article script")).toBeNull();
    // Served directly by the backend, never through /_next/image.
    const src = screen.getByRole("img", { name: "The Quiet Harbour poster" }).getAttribute("src")!;
    expect(new URL(src, "http://localhost").pathname).toBe(FULL.posterUrl);
    expect(src).not.toContain("/_next/image");
    // No TMDB data on this page.
    expect(screen.queryByText(/TMDB/)).toBeNull();
    expect(screen.queryByRole("heading", { name: "Top Cast" })).toBeNull();
    expect(screen.queryByText(/\/ 10/)).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Watch Trailer" }));
    const iframe = (await screen.findByRole("dialog")).querySelector("iframe")!;
    expect(iframe.src).toMatch(/^https:\/\/www\.youtube-nocookie\.com\/embed\/dQw4w9WgXcQ/);

    expect(calls.some((c) => c.path === `/catalogue/movies/${MOVIE_ID}/reviews`)).toBe(true);
  });

  it("renders a minimal entry without trailer, credits or genres", async () => {
    serve(MINIMAL);
    renderWithAuth(<CatalogueMovieDetailClient rawId={MOVIE_ID} />);
    expect(await screen.findByRole("heading", { level: 1, name: "The Quiet Harbour" })).toBeInTheDocument();
    expect(screen.getByText("No overview is available for this title.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Watch Trailer" })).toBeNull();
    expect(screen.queryByText(/^Poster:/)).toBeNull();
    expect(screen.queryByRole("list", { name: "Genres" })).toBeNull();
  });

  it("shows the not-found state for 404 and for a malformed id", async () => {
    serve(apiError(404, "MOVIE_NOT_FOUND", "Movie not found"));
    const { unmount } = renderWithAuth(<CatalogueMovieDetailClient rawId={MOVIE_ID} />);
    expect(await screen.findByRole("heading", { name: "Movie not found" })).toBeInTheDocument();
    unmount();

    const calls = serve(FULL);
    renderWithAuth(<CatalogueMovieDetailClient rawId="not-a-uuid" />);
    expect(await screen.findByRole("heading", { name: "Movie not found" })).toBeInTheDocument();
    expect(calls.some((c) => c.path.startsWith("/catalogue/"))).toBe(false);
  });
});
