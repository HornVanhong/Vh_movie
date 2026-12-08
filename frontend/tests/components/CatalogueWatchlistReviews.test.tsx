import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MovieReviewsSection } from "@/components/reviews/MovieReviewsSection";
import { WatchlistButton } from "@/components/watchlist/WatchlistButton";
import { WatchlistClient } from "@/components/watchlist/WatchlistClient";
import { MOVIE_ID, USER_ME, installFetch, json, paged, renderWithAuth, setCsrfCookie } from "../support/admin-fixtures";

const pushMock = vi.fn();
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}));

const CATALOGUE = { source: "CATALOGUE", id: MOVIE_ID } as const;
const EMPTY_REVIEWS = { averageRating: null, reviewCount: 0, reviews: paged([]) };

describe("Catalogue watchlist and reviews (TC-134, FR-040, FR-041, FR-008)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
    setCsrfCookie();
  });

  it("WatchlistButton uses the catalogue status, add and remove endpoints", async () => {
    let saved = false;
    const calls = installFetch(USER_ME, (c) => {
      if (c.path === `/users/me/watchlist/catalogue/${MOVIE_ID}/status`)
        return json({ movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: MOVIE_ID, inWatchlist: saved });
      if (c.path === "/users/me/watchlist" && c.method === "POST") {
        saved = true;
        return json({ id: "w1" }, 201);
      }
      if (c.path === `/users/me/watchlist/catalogue/${MOVIE_ID}` && c.method === "DELETE") {
        saved = false;
        return new Response(null, { status: 204 });
      }
      return undefined;
    });
    renderWithAuth(<WatchlistButton movie={CATALOGUE} movieTitle="Harbour Lights" />);

    const add = await screen.findByRole("button", { name: "Add Harbour Lights to watchlist" });
    await waitFor(() => expect(add).toBeEnabled());
    fireEvent.click(add);
    const remove = await screen.findByRole("button", { name: "Remove Harbour Lights from watchlist" });
    expect(calls.find((c) => c.method === "POST")!.body).toEqual({ catalogueMovieId: MOVIE_ID });
    await waitFor(() => expect(remove).toBeEnabled());
    fireEvent.click(remove);
    await screen.findByRole("button", { name: "Add Harbour Lights to watchlist" });
    expect(calls.some((c) => c.method === "DELETE" && c.path === `/users/me/watchlist/catalogue/${MOVIE_ID}`)).toBe(true);
  });

  it("WatchlistClient links catalogue items to /movies/custom/{id} with posterUrl; TMDB items are unchanged", async () => {
    const items = [
      { id: "w1", movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: MOVIE_ID, movieTitle: "Harbour Lights",
        posterPath: null, posterUrl: "/api/v1/catalogue/images/99999999-2222-4333-8444-555555555555", releaseYear: 2026, createdAt: "2026-12-02T09:00:00Z" },
      { id: "w2", movieSource: "TMDB", tmdbMovieId: 550, catalogueMovieId: null, movieTitle: "Fight Club",
        posterPath: "/fc.jpg", posterUrl: null, releaseYear: 1999, createdAt: "2026-12-01T09:00:00Z" },
    ];
    const calls = installFetch(USER_ME, (c) => {
      if (c.path === "/users/me/watchlist" && c.method === "GET") return json(paged(items));
      if (c.method === "DELETE") return new Response(null, { status: 204 });
      return undefined;
    });
    renderWithAuth(<WatchlistClient />);

    const catalogueLink = await screen.findByRole("link", { name: "Harbour Lights poster" });
    expect(catalogueLink).toHaveAttribute("href", `/movies/custom/${MOVIE_ID}`);
    const poster = within(catalogueLink).getByRole("img");
    expect(new URL(poster.getAttribute("src")!, "http://localhost").pathname).toBe(items[0].posterUrl);
    expect(screen.getByRole("link", { name: "Fight Club poster" })).toHaveAttribute("href", "/movies/550");
    expect(within(screen.getByRole("link", { name: "Fight Club poster" })).getByRole("img").getAttribute("src")).toContain("image.tmdb.org");

    fireEvent.click(screen.getByRole("button", { name: "Remove Harbour Lights from watchlist" }));
    await waitFor(() =>
      expect(calls.some((c) => c.method === "DELETE" && c.path === `/users/me/watchlist/catalogue/${MOVIE_ID}`)).toBe(true)
    );
  });

  it("MovieReviewsSection reads and posts reviews on the catalogue path", async () => {
    const calls = installFetch(USER_ME, (c) => {
      if (c.path === `/catalogue/movies/${MOVIE_ID}/reviews` && c.method === "GET") return json(EMPTY_REVIEWS);
      if (c.path === `/catalogue/movies/${MOVIE_ID}/reviews` && c.method === "POST")
        return json({ id: "r1", movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: MOVIE_ID }, 201);
      return undefined;
    });
    renderWithAuth(<MovieReviewsSection movie={CATALOGUE} movieTitle="Harbour Lights" />);

    const star = await screen.findByRole("radio", { name: /4 stars?/i });
    fireEvent.click(star);
    fireEvent.click(screen.getByRole("button", { name: /submit|post|publish/i }));
    await waitFor(() => expect(calls.some((c) => c.method === "POST")).toBe(true));
    const post = calls.find((c) => c.method === "POST")!;
    expect(post.path).toBe(`/catalogue/movies/${MOVIE_ID}/reviews`);
    expect(post.body).toEqual({ rating: 4, content: null });
    expect(calls.some((c) => c.path.startsWith("/movies/"))).toBe(false);
  });
});
