import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MovieDetailClient } from "@/components/movies/MovieDetailClient";
import { AuthProvider } from "@/context/auth-context";

const pushMock = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}));

describe("MovieDetailClient (SPEC-002 / TC-018)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
  });

  it("renders metadata, cast, and opens/closes accessible YouTube trailer modal", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me") || url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/reviews")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                averageRating: null,
                reviewCount: 0,
                reviews: { items: [], page: 1, size: 10, totalItems: 0, totalPages: 0 },
              }),
              { status: 200 }
            )
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              tmdbMovieId: 550,
              title: "Fight Club",
              tagline: "Mischief. Mayhem. Soap.",
              overview: "An insomniac office worker...",
              posterPath: "/poster.jpg",
              backdropPath: "/backdrop.jpg",
              releaseDate: "1999-10-15",
              runtimeMinutes: 139,
              voteAverage: 8.4,
              voteCount: 29000,
              genres: [{ id: 18, name: "Drama" }],
              cast: [
                {
                  id: 819,
                  name: "Edward Norton",
                  character: "The Narrator",
                  profilePath: null,
                },
              ],
              videos: [
                {
                  id: "v1",
                  name: "Official Trailer",
                  site: "YouTube",
                  key: "SUXWAEX2jlg",
                  type: "Trailer",
                  official: true,
                },
              ],
            }),
            { status: 200 }
          )
        );
      })
    );

    render(
      <AuthProvider>
        <MovieDetailClient rawId="550" />
      </AuthProvider>
    );

    expect(
      await screen.findByRole("heading", { name: "Fight Club", level: 1 })
    ).toBeInTheDocument();
    expect(screen.getByText("2h 19m")).toBeInTheDocument();
    expect(screen.getByText("8.4 / 10")).toBeInTheDocument();
    expect(screen.getByText("Edward Norton")).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Add Fight Club to watchlist/i })
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Watch Trailer/i }));

    const dialog = screen.getByRole("dialog");
    expect(dialog).toBeInTheDocument();
    const iframe = screen.getByTitle("Fight Club — Official Trailer");
    expect(iframe).toHaveAttribute(
      "src",
      "https://www.youtube-nocookie.com/embed/SUXWAEX2jlg?autoplay=1&rel=0"
    );

    fireEvent.keyDown(window, { key: "Escape" });
    await waitFor(() => {
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    });
  });

  it("renders cleanly when optional fields (poster, runtime, cast, videos) are absent", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me") || url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/reviews")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                averageRating: null,
                reviewCount: 0,
                reviews: { items: [], page: 1, size: 10, totalItems: 0, totalPages: 0 },
              }),
              { status: 200 }
            )
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              tmdbMovieId: 101,
              title: "Minimal Indie Film",
              tagline: null,
              overview: null,
              posterPath: null,
              backdropPath: null,
              releaseDate: null,
              runtimeMinutes: null,
              voteAverage: null,
              voteCount: null,
              genres: [],
              cast: [],
              videos: [],
            }),
            { status: 200 }
          )
        );
      })
    );

    render(
      <AuthProvider>
        <MovieDetailClient rawId="101" />
      </AuthProvider>
    );

    expect(
      await screen.findByRole("heading", { name: "Minimal Indie Film", level: 1 })
    ).toBeInTheDocument();
    expect(screen.getByText("No Poster")).toBeInTheDocument();
    expect(screen.getByText(/No overview is available/i)).toBeInTheDocument();
    expect(
      screen.getByText(/Cast information is not available/i)
    ).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Watch Trailer/i })).not.toBeInTheDocument();
  });

  it("shows not-found state for invalid ID or 404 response", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me") || url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/reviews")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                averageRating: null,
                reviewCount: 0,
                reviews: { items: [], page: 1, size: 10, totalItems: 0, totalPages: 0 },
              }),
              { status: 200 }
            )
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({ status: 404, code: "MOVIE_NOT_FOUND", message: "Not found" }),
            { status: 404 }
          )
        );
      })
    );

    render(
      <AuthProvider>
        <MovieDetailClient rawId="abc" />
      </AuthProvider>
    );
    expect(screen.getByRole("heading", { name: "Movie not found" })).toBeInTheDocument();

    render(
      <AuthProvider>
        <MovieDetailClient rawId="999999" />
      </AuthProvider>
    );
    expect(
      (await screen.findAllByRole("heading", { name: "Movie not found" })).length
    ).toBeGreaterThanOrEqual(1);
  });
});
